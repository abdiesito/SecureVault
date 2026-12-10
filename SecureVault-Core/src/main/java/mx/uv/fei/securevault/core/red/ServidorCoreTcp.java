package mx.uv.fei.securevault.core.red;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioProxyCore;

public final class ServidorCoreTcp implements AutoCloseable {

    public static final int PUERTO = 9443;
    private static final int MAX_TRAMA = 256 * 1024;
    private static final int PLAZO_MS = 3_000;

    private final int puerto;
    private final ManejadorPeticionProxy manejador;
    private final Gson gson = new Gson();
    private final ThreadPoolExecutor hilos = new ThreadPoolExecutor(
            4, 4, 0, TimeUnit.SECONDS, new SynchronousQueue<>());

    private volatile ServerSocket listener;
    private volatile boolean cerrado;

    public ServidorCoreTcp(int puerto, ManejadorPeticionProxy manejador) {
        if (puerto < 0 || puerto > 65535) {
            throw new IllegalArgumentException("Puerto TCP inválido");
        }
        this.puerto = puerto;
        this.manejador = manejador;
    }

    public void servir() throws IOException {
        try (ServerSocket servidor = abrir()) {
            while (!cerrado) {
                despachar(servidor.accept());
            }
        } catch (IOException fallo) {
            if (!cerrado) {
                throw fallo;
            }
        }
    }

    public int puertoLocal() {
        ServerSocket servidor = listener;
        return servidor == null ? -1 : servidor.getLocalPort();
    }

    private synchronized ServerSocket abrir() throws IOException {
        if (cerrado || listener != null) {
            throw new IOException("Listener no disponible");
        }
        ServerSocket candidato = new ServerSocket();
        try {
            candidato.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), puerto), 16);
            listener = candidato;
            return candidato;
        } catch (IOException fallo) {
            candidato.close();
            throw fallo;
        }
    }

    private void despachar(Socket socket) throws IOException {
        try {
            hilos.execute(() -> atender(socket));
        } catch (RejectedExecutionException ocupado) {
            socket.close();
        }
    }

    private void atender(Socket socket) {
        try (Socket peticion = socket) {
            byte[] bytes = leerTrama(new EntradaConPlazo(peticion));
            String json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            EnvoltorioProxyCore sobre = gson.fromJson(json, EnvoltorioProxyCore.class);
            byte[] respuesta = gson.toJson(manejador.responder(sobre)).getBytes(StandardCharsets.UTF_8);
            if (respuesta.length > MAX_TRAMA) {
                return;
            }
            DataOutputStream out = new DataOutputStream(peticion.getOutputStream());
            out.writeInt(respuesta.length);
            out.write(respuesta);
            out.flush();
        } catch (IOException | GeneralSecurityException | JsonParseException invalida) {
            // El cierre es la respuesta de frontera para tramas o sobres inválidos.
        }
    }

    static byte[] leerTrama(InputStream entrada) throws IOException {
        DataInputStream datos = new DataInputStream(entrada);
        int longitud = datos.readInt();
        if (longitud <= 0 || longitud > MAX_TRAMA) {
            throw new IOException("Longitud de trama inválida");
        }
        byte[] bytes = new byte[longitud];
        datos.readFully(bytes);
        return bytes;
    }

    @Override
    public synchronized void close() throws IOException {
        cerrado = true;
        hilos.shutdownNow();
        if (listener != null) {
            listener.close();
        }
    }

    private static final class EntradaConPlazo extends FilterInputStream {
        private final Socket socket;
        private final long limite = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(PLAZO_MS);

        private EntradaConPlazo(Socket socket) throws IOException {
            super(socket.getInputStream());
            this.socket = socket;
        }

        @Override
        public int read() throws IOException {
            limitar();
            return in.read();
        }

        @Override
        public int read(byte[] bytes, int inicio, int cantidad) throws IOException {
            limitar();
            return in.read(bytes, inicio, cantidad);
        }

        private void limitar() throws IOException {
            long restante = limite - System.nanoTime();
            if (restante <= 0) {
                throw new SocketTimeoutException("Plazo de trama agotado");
            }
            socket.setSoTimeout((int) Math.max(1, TimeUnit.NANOSECONDS.toMillis(restante)));
        }
    }
}

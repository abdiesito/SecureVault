package mx.uv.fei.securevault.consola;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.TimeUnit;

public final class LectorTramaAcotada {

    static final int MAX_TRAMA_CLIENTE = 65536;
    private final int maxTrama;

    public LectorTramaAcotada() {
        this(MAX_TRAMA_CLIENTE);
    }

    LectorTramaAcotada(int maxTrama) {
        this.maxTrama = maxTrama;
    }

    public byte[] leer(InputStream entrada) throws IOException {
        DataInputStream datos = new DataInputStream(entrada);
        int longitud = datos.readInt();
        validarLongitud(longitud);
        byte[] cuerpo = new byte[longitud];
        datos.readFully(cuerpo);
        return cuerpo;
    }

    byte[] leer(Socket socket, int plazoMs) throws IOException {
        return leer(new EntradaConPlazo(socket, plazoMs));
    }

    public void escribir(OutputStream salida, byte[] cuerpo) throws IOException {
        validarLongitud(cuerpo.length);
        DataOutputStream datos = new DataOutputStream(salida);
        datos.writeInt(cuerpo.length);
        datos.write(cuerpo);
        datos.flush();
    }

    private void validarLongitud(int longitud) throws IOException {
        if (longitud < 1 || longitud > maxTrama) {
            throw new IOException("Longitud de trama inválida");
        }
    }

    private static final class EntradaConPlazo extends FilterInputStream {

        private final Socket socket;
        private final long limite;

        private EntradaConPlazo(Socket socket, int plazoMs) throws IOException {
            super(socket.getInputStream());
            this.socket = socket;
            this.limite = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(plazoMs);
        }

        @Override
        public int read() throws IOException {
            ajustarPlazo();
            return in.read();
        }

        @Override
        public int read(byte[] destino, int offset, int longitud) throws IOException {
            ajustarPlazo();
            return in.read(destino, offset, longitud);
        }

        private void ajustarPlazo() throws IOException {
            long restante = limite - System.nanoTime();
            if (restante <= 0) {
                throw new SocketTimeoutException("Venció el plazo de lectura de la trama");
            }
            int milisegundos = (int) Math.max(1, TimeUnit.NANOSECONDS.toMillis(restante));
            if (socket.getSoTimeout() != milisegundos) {
                socket.setSoTimeout(milisegundos);
            }
        }
    }
}

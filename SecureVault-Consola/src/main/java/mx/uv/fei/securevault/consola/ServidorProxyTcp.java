package mx.uv.fei.securevault.consola;

import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class ServidorProxyTcp implements AutoCloseable {

    private static final int TRABAJADORES = 8;
    private static final int PENDIENTES_TCP = 16;
    private static final int PLAZO_MS = 3000;

    private final ServerSocket listener;
    private final ProcesadorTrama procesador;
    private final LimitadorTasaIp limitador = new LimitadorTasaIp();
    private final LectorTramaAcotada tramas = new LectorTramaAcotada();
    private final ThreadPoolExecutor trabajadores = new ThreadPoolExecutor(
            TRABAJADORES, TRABAJADORES, 0, TimeUnit.SECONDS, new SynchronousQueue<>());
    private final Set<Socket> activos = new HashSet<>();

    ServidorProxyTcp(String host, int puerto, ProcesadorTrama procesador) throws IOException {
        this.procesador = Objects.requireNonNull(procesador, "procesador");
        ServerSocket candidato = new ServerSocket();
        try {
            candidato.bind(new InetSocketAddress(host, puerto), PENDIENTES_TCP);
            this.listener = candidato;
        } catch (IOException | IllegalArgumentException fallo) {
            cerrar(candidato);
            throw fallo;
        }
    }

    public void servir() throws IOException {
        try {
            while (!listener.isClosed()) {
                despachar(listener.accept());
            }
        } catch (IOException fallo) {
            if (!listener.isClosed()) {
                throw fallo;
            }
        }
    }

    public int puertoLocal() {
        return listener.getLocalPort();
    }

    private synchronized void despachar(Socket socket) {
        if (listener.isClosed() || !limitador.admitir(socket.getInetAddress())) {
            cerrar(socket);
            return;
        }
        activos.add(socket);
        try {
            trabajadores.execute(() -> atender(socket));
        } catch (RejectedExecutionException saturado) {
            activos.remove(socket);
            cerrar(socket);
        }
    }

    private void atender(Socket socket) {
        try (Socket cliente = socket) {
            byte[] peticion = tramas.leer(cliente, PLAZO_MS);
            byte[] respuesta = procesador.procesar(peticion);
            tramas.escribir(cliente.getOutputStream(), respuesta);
        } catch (IOException | GeneralSecurityException rechazada) {
            // En la frontera un rechazo se comunica cerrando la conexión.
        } finally {
            synchronized (this) {
                activos.remove(socket);
            }
        }
    }

    @Override
    public synchronized void close() throws IOException {
        try {
            listener.close();
        } finally {
            trabajadores.shutdownNow();
            activos.forEach(ServidorProxyTcp::cerrar);
            activos.clear();
        }
    }

    private static void cerrar(Closeable conexion) {
        try {
            conexion.close();
        } catch (IOException cierreFallido) {
            // No hay transporte disponible para recuperar el cierre.
        }
    }

    @FunctionalInterface
    interface ProcesadorTrama {
        byte[] procesar(byte[] peticion) throws IOException, GeneralSecurityException;
    }
}

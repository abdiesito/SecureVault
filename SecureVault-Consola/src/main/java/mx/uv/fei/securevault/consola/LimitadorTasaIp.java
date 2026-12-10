package mx.uv.fei.securevault.consola;

import java.net.InetAddress;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public final class LimitadorTasaIp {

    private static final long VENTANA_NS = TimeUnit.SECONDS.toNanos(10);
    private static final int MAX_CONEXIONES = 10;
    private static final int MAX_DIRECCIONES = 4096;

    private final LongSupplier reloj;
    private final int maxDirecciones;
    private final Map<InetAddress, Deque<Long>> admisiones = new LinkedHashMap<>();

    public LimitadorTasaIp() {
        this(System::nanoTime, MAX_DIRECCIONES);
    }

    LimitadorTasaIp(LongSupplier reloj, int maxDirecciones) {
        this.reloj = reloj;
        this.maxDirecciones = maxDirecciones;
    }

    public synchronized boolean admitir(InetAddress ip) {
        long ahora = reloj.getAsLong();
        liberarDireccionesVencidas(ahora);
        Deque<Long> historial = admisiones.get(ip);
        if (historial == null) {
            if (admisiones.size() >= maxDirecciones) {
                return false;
            }
            historial = new ArrayDeque<>(MAX_CONEXIONES);
        }
        while (!historial.isEmpty() && vencio(historial.getFirst(), ahora)) {
            historial.removeFirst();
        }
        if (historial.size() >= MAX_CONEXIONES) {
            return false;
        }
        historial.addLast(ahora);
        // Mantiene el mapa en orden de última admisión válida.
        admisiones.remove(ip);
        admisiones.put(ip, historial);
        return true;
    }

    private void liberarDireccionesVencidas(long ahora) {
        Iterator<Deque<Long>> historiales = admisiones.values().iterator();
        while (historiales.hasNext() && vencio(historiales.next().getLast(), ahora)) {
            historiales.remove();
        }
    }

    private static boolean vencio(long instante, long ahora) {
        return ahora - instante >= VENTANA_NS;
    }
}

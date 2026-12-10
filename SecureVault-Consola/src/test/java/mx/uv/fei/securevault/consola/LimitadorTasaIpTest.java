package mx.uv.fei.securevault.consola;

import java.net.InetAddress;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;

import static org.junit.Assert.*;

public class LimitadorTasaIpTest {

    @Test
    public void liberaCadaPermisoAlVencerSuVentana() throws Exception {
        AtomicLong reloj = new AtomicLong();
        LimitadorTasaIp limitador = new LimitadorTasaIp(reloj::get, 16);
        InetAddress ip = InetAddress.getByName("192.0.2.1");
        assertTrue(limitador.admitir(ip));
        reloj.set(TimeUnit.SECONDS.toNanos(1));
        for (int i = 0; i < 9; i++) {
            assertTrue(limitador.admitir(ip));
        }
        reloj.set(TimeUnit.SECONDS.toNanos(10) - 1);
        assertFalse(limitador.admitir(ip));
        reloj.incrementAndGet();
        assertTrue(limitador.admitir(ip));
        assertFalse(limitador.admitir(ip));
        reloj.set(TimeUnit.SECONDS.toNanos(11));
        assertTrue(limitador.admitir(ip));
    }

    @Test
    public void conservaLasCuotasPorIpYLiberaElRegistroInactivo() throws Exception {
        AtomicLong reloj = new AtomicLong();
        LimitadorTasaIp limitador = new LimitadorTasaIp(reloj::get, 2);
        InetAddress primera = InetAddress.getByName("192.0.2.1");
        InetAddress segunda = InetAddress.getByName("192.0.2.2");
        InetAddress tercera = InetAddress.getByName("192.0.2.3");
        for (int i = 0; i < 10; i++) {
            assertTrue(limitador.admitir(primera));
        }
        assertFalse(limitador.admitir(primera));
        assertTrue(limitador.admitir(segunda));
        assertFalse(limitador.admitir(tercera));
        reloj.set(TimeUnit.SECONDS.toNanos(10));
        assertTrue(limitador.admitir(tercera));
    }
}

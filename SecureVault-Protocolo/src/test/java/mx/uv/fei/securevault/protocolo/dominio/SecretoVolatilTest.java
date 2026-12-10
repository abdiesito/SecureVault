package mx.uv.fei.securevault.protocolo.dominio;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

import static mx.uv.fei.securevault.protocolo.dominio.MemoriaTestFixtures.bufferInterno;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class SecretoVolatilTest {

    @Test
    public void secretoConsumeUnaCopiaYLimpiaElBufferInterno() throws ReflectiveOperationException {
        byte[] entrada = {1, 0, -3};
        try (SecretoVolatil secreto = new SecretoVolatil(entrada)) {
            byte[] interno = (byte[]) bufferInterno(secreto);
            entrada[0] = 7;

            byte[] salida = secreto.consumir();
            assertArrayEquals(new byte[]{1, 0, -3}, salida);
            assertArrayEquals(new byte[3], interno);
            salida[1] = 9;
            assertArrayEquals(new byte[3], interno);
            assertThrows(IllegalStateException.class, secreto::consumir);
        }
    }

    @Test
    public void secretoCerradoSeLimpiaYNoSePuedeLeer() throws ReflectiveOperationException {
        SecretoVolatil secreto = new SecretoVolatil(new byte[]{9});
        byte[] interno = (byte[]) bufferInterno(secreto);
        secreto.close();
        secreto.close();

        assertArrayEquals(new byte[1], interno);
        assertThrows(IllegalStateException.class, secreto::consumir);
    }

    @Test
    public void secretoRechazaEntradasNulasOVacias() {
        assertThrows(IllegalArgumentException.class, () -> new SecretoVolatil(null));
        assertThrows(IllegalArgumentException.class, () -> new SecretoVolatil(new byte[0]));
        try (SecretoVolatil cero = new SecretoVolatil(new byte[]{0})) {
            assertArrayEquals(new byte[]{0}, cero.consumir());
        }
    }

    @Test
    public void soloUnConsumidorObtieneElSecreto() throws Exception {
        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        try (SecretoVolatil secreto = new SecretoVolatil(new byte[]{7})) {
            Future<Boolean> primero = ejecutor.submit(() -> intentarConsumir(secreto, inicio));
            Future<Boolean> segundo = ejecutor.submit(() -> intentarConsumir(secreto, inicio));
            inicio.countDown();

            assertNotEquals(primero.get(5, TimeUnit.SECONDS), segundo.get(5, TimeUnit.SECONDS));
        } finally {
            ejecutor.shutdownNow();
        }
    }

    private static boolean intentarConsumir(SecretoVolatil secreto, CountDownLatch inicio)
            throws InterruptedException {
        assertTrue(inicio.await(5, TimeUnit.SECONDS));
        try {
            assertArrayEquals(new byte[]{7}, secreto.consumir());
            return true;
        } catch (IllegalStateException agotado) {
            return false;
        }
    }
}

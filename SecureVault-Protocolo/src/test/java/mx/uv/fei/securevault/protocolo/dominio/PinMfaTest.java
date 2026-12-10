package mx.uv.fei.securevault.protocolo.dominio;

import org.junit.Test;

import static mx.uv.fei.securevault.protocolo.dominio.MemoriaTestFixtures.bufferInterno;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThrows;

public class PinMfaTest {

    @Test
    public void pinConsumeUnaCopiaYLimpiaElBufferInterno() throws ReflectiveOperationException {
        char[] entrada = {'0', '1', '2', '3', '4', '5'};
        try (PinMfa pin = new PinMfa(entrada)) {
            char[] interno = (char[]) bufferInterno(pin);
            entrada[0] = '9';

            char[] salida = pin.consumir();
            assertArrayEquals(new char[]{'0', '1', '2', '3', '4', '5'}, salida);
            assertArrayEquals(new char[6], interno);
            salida[1] = '8';
            assertArrayEquals(new char[6], interno);
            assertThrows(IllegalStateException.class, pin::consumir);
        }
    }

    @Test
    public void pinCerradoSeLimpiaYNoSePuedeLeer() throws ReflectiveOperationException {
        PinMfa pin = new PinMfa(new char[]{'1', '2', '3', '4', '5', '6'});
        char[] interno = (char[]) bufferInterno(pin);
        pin.close();
        pin.close();

        assertArrayEquals(new char[6], interno);
        assertThrows(IllegalStateException.class, pin::consumir);
    }

    @Test
    public void pinRechazaLongitudesInvalidasYCaracteresNoAscii() {
        for (char[] invalido : new char[][]{null, new char[0], "12345".toCharArray(),
                "1234567".toCharArray(), "12345９".toCharArray(), "1234-5".toCharArray()}) {
            assertThrows(IllegalArgumentException.class, () -> new PinMfa(invalido));
        }
    }
}

package mx.uv.fei.securevault.cliente.utilidades;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import org.junit.Test;

/** RF-01, RNF-06, CU-01. */
public class TecladoMfaTest {

    private static void pulsar(TecladoMfa teclado, String digitos) {
        for (char digito : digitos.toCharArray()) {
            teclado.pulsar(digito);
        }
    }

    @Test
    public void entregaElPinCorregidoYQuedaVacio() {
        TecladoMfa teclado = new TecladoMfa();
        pulsar(teclado, "019");
        teclado.borrar();
        pulsar(teclado, "23459");

        try (PinMfa pin = teclado.tomarPin()) {
            assertArrayEquals("012345".toCharArray(), pin.consumir());
        }
        assertEquals(0, teclado.cantidad());
    }

    @Test
    public void soloAdmiteSeisDigitosAscii() {
        TecladoMfa teclado = new TecladoMfa();
        assertThrows(IllegalArgumentException.class, () -> teclado.pulsar('a'));
        pulsar(teclado, "12345");
        assertThrows(IllegalStateException.class, teclado::tomarPin);

        teclado.limpiar();
        assertEquals(0, teclado.cantidad());
    }
}

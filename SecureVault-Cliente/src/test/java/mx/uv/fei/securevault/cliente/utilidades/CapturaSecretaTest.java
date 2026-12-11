package mx.uv.fei.securevault.cliente.utilidades;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

/** RNF-06, CU-01. */
public class CapturaSecretaTest {

    @Test
    public void entregaLoPulsadoYBorraSuMemoria() {
        char[] memoria = new char[4];
        CapturaSecreta captura = new CapturaSecreta(memoria);
        captura.borrar();
        captura.pulsar('A');
        captura.pulsar('x');
        captura.borrar();
        captura.pulsar(' ');
        captura.pulsar('~');

        assertArrayEquals(new char[] {'A', ' ', '~'}, captura.tomar());
        assertArrayEquals(new char[4], memoria);
        assertEquals(0, captura.cantidad());
    }

    @Test
    public void limitaA128YRechazaTeclasNoImprimibles() {
        CapturaSecreta captura = new CapturaSecreta();
        assertThrows(IllegalStateException.class, captura::tomar);
        assertThrows(IllegalArgumentException.class, () -> captura.pulsar('\n'));
        assertThrows(IllegalArgumentException.class, () -> captura.pulsar('ñ'));
        for (int i = 0; i < 130; i++) {
            captura.pulsar('a');
        }

        assertEquals(128, captura.cantidad());
        captura.limpiar();
        assertEquals(0, captura.cantidad());
    }
}

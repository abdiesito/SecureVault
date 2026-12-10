package mx.uv.fei.securevault.consola;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import org.junit.Test;

import static org.junit.Assert.*;

public class LectorTramaAcotadaTest {

    private final LectorTramaAcotada tramas = new LectorTramaAcotada();

    @Test
    public void admiteExactamente65536BytesYDejaIntactaLaSiguienteTrama() throws Exception {
        byte[] cuerpo = new byte[65536];
        cuerpo[cuerpo.length - 1] = 101;
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        tramas.escribir(salida, cuerpo);
        tramas.escribir(salida, new byte[]{42});
        ByteArrayInputStream entrada = new ByteArrayInputStream(salida.toByteArray());

        assertArrayEquals(cuerpo, tramas.leer(entrada));
        assertArrayEquals(new byte[]{42}, tramas.leer(entrada));
    }

    @Test
    public void rechazaTamanosInvalidosAntesDeLeerElCuerpo() {
        for (int longitud : new int[]{-1, 0, 65537}) {
            byte[] cabecera = ByteBuffer.allocate(5).putInt(longitud).put((byte) 42).array();
            ByteArrayInputStream entrada = new ByteArrayInputStream(cabecera);
            assertThrows(IOException.class, () -> tramas.leer(entrada));
            assertEquals(1, entrada.available());
        }
    }

    @Test
    public void rechazaCabeceraOCuerpoTruncados() {
        assertThrows(EOFException.class, () -> tramas.leer(new ByteArrayInputStream(new byte[3])));
        byte[] truncada = ByteBuffer.allocate(5).putInt(2).put((byte) 42).array();
        assertThrows(EOFException.class, () -> tramas.leer(new ByteArrayInputStream(truncada)));
    }

    @Test
    public void rechazaEscrituraFueraDelLimiteSinEnviarLaCabecera() {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        assertThrows(IOException.class, () -> tramas.escribir(salida, new byte[65537]));
        assertEquals(0, salida.size());
    }
}

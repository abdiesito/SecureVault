package mx.uv.fei.securevault.protocolo.dominio;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

public class IdUsuarioTest {

    @Test
    public void aceptaIdentificadoresPositivosYComparaPorValor() {
        assertEquals(1, new IdUsuario(1).getValor());
        assertEquals(Integer.MAX_VALUE, new IdUsuario(Integer.MAX_VALUE).getValor());
        assertEquals(new IdUsuario(27), new IdUsuario(27));
        assertEquals(new IdUsuario(27).hashCode(), new IdUsuario(27).hashCode());
        assertNotEquals(new IdUsuario(27), new IdUsuario(28));
    }

    @Test
    public void rechazaIdentificadoresNoPositivos() {
        assertThrows(IllegalArgumentException.class, () -> new IdUsuario(0));
        assertThrows(IllegalArgumentException.class, () -> new IdUsuario(-1));
    }
}

package mx.uv.fei.securevault.core.servicio;

import mx.uv.fei.securevault.protocolo.dominio.*;
import org.junit.Test;
import static mx.uv.fei.securevault.core.CoreFixtures.*;
import static org.junit.Assert.*;

public class ServicioAutenticacionTest {
    @Test
    public void emiteTokenConJtiYRechazaReusoDelPinYRevocacion() throws Exception {
        EntornoCoreTestFixtures e = new EntornoCoreTestFixtures();
        ServicioAutenticacion servicio = e.autenticacion;
        char[] clave = "clave de prueba".toCharArray();
        String compacto = servicio.iniciar("operador", clave, new PinMfa("119246".toCharArray()));
        assertArrayEquals(new char[clave.length], clave);
        TokenAcceso token = servicio.validarToken(compacto);
        assertNotNull(token.getJti());
        assertEquals(RolUsuario.OPERADOR, token.getRol());
        assertThrows(java.security.GeneralSecurityException.class, () ->
                servicio.iniciar("operador", "clave de prueba".toCharArray(), new PinMfa("119246".toCharArray())));
        servicio.revocar(token);
        assertThrows(java.security.GeneralSecurityException.class, () -> servicio.validarToken(compacto));
    }
}

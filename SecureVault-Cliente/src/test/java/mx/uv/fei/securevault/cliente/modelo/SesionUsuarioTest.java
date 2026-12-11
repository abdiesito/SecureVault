package mx.uv.fei.securevault.cliente.modelo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import java.security.GeneralSecurityException;

import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import org.junit.Test;

/** RF-01, CU-01. */
public class SesionUsuarioTest {

    @Test
    public void leeIdentidadYRolSinExponerElToken() throws Exception {
        SesionUsuario sesion = ModeloFixtures.sesion(7, "AUDITOR");

        assertEquals(7, sesion.getId().getValor());
        assertEquals(RolUsuario.AUDITOR, sesion.getRol());
        assertFalse(sesion.toString().contains(sesion.getToken()));
    }

    @Test
    public void rechazaTokensMalFormados() {
        String[] invalidos = {null, "a.b", "a.%%%.c", ModeloFixtures.token("no json"),
            ModeloFixtures.token("{\"rol\":\"AUDITOR\"}"),
            ModeloFixtures.token("{\"sub\":\"7\",\"rol\":\"ADMIN\"}")};

        for (String token : invalidos) {
            assertThrows(GeneralSecurityException.class, () -> SesionUsuario.desdeToken(token));
        }
    }
}

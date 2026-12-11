package mx.uv.fei.securevault.cliente.modelo.pojo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import mx.uv.fei.securevault.cliente.ModeloFixtures;
import java.security.GeneralSecurityException;

import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import org.junit.Test;

/** RF-01, CU-01. */
public class SesionTest {

    @Test
    public void leeIdentidadYRolSinExponerElToken() throws Exception {
        Sesion sesion = ModeloFixtures.sesion(7, "AUDITOR");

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
            assertThrows(GeneralSecurityException.class, () -> Sesion.desdeToken(token));
        }
    }
}

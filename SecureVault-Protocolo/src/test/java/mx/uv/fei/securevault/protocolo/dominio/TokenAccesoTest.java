package mx.uv.fei.securevault.protocolo.dominio;

import java.util.UUID;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class TokenAccesoTest {

    private static final UUID JTI = UUID.fromString("af0bb73b-bc79-48c4-9efc-a1d87a7b9fe1");
    private static final IdUsuario USUARIO = new IdUsuario(7);

    @Test
    public void conservaLosClaimsYLaExpiracionDe64Bits() {
        long expiracion = 4_102_444_800L;
        TokenAcceso token = new TokenAcceso(JTI, USUARIO, RolUsuario.AUDITOR, expiracion);

        assertEquals(JTI, token.getJti());
        assertEquals(USUARIO, token.getSub());
        assertEquals(RolUsuario.AUDITOR, token.getRol());
        assertEquals(expiracion, token.getExp());
    }

    @Test
    public void exigeExpiracionPositivaYClaimsObligatorios() {
        assertThrows(IllegalArgumentException.class, () -> new TokenAcceso(JTI, USUARIO, RolUsuario.AUDITOR, 0));
        assertThrows(IllegalArgumentException.class, () -> new TokenAcceso(JTI, USUARIO, RolUsuario.AUDITOR, -1));
        assertThrows(NullPointerException.class, () -> new TokenAcceso(null, USUARIO, RolUsuario.AUDITOR, 1));
        assertThrows(NullPointerException.class, () -> new TokenAcceso(JTI, null, RolUsuario.AUDITOR, 1));
        assertThrows(NullPointerException.class, () -> new TokenAcceso(JTI, USUARIO, null, 1));
    }
}

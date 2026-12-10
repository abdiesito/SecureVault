package mx.uv.fei.securevault.protocolo.dominio;

import java.util.Arrays;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;

public class RolUsuarioTest {

    @Test
    public void exponeExactamenteLosRolesDelContrato() {
        assertArrayEquals(new String[]{"OPERADOR", "AUTORIZADOR", "AUDITOR"},
                Arrays.stream(RolUsuario.values()).map(Enum::name).toArray(String[]::new));
    }
}

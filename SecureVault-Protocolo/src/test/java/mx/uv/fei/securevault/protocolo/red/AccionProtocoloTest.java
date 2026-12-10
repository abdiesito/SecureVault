package mx.uv.fei.securevault.protocolo.red;

import java.util.Arrays;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;

public class AccionProtocoloTest {

    @Test
    public void exponeLasAccionesDelContrato() {
        assertArrayEquals(new String[]{
                "LOGIN_MFA", "REGISTRAR_ORDEN", "LISTAR_ORDENES", "RESOLVER_ORDEN",
                "CONSULTAR_BITACORA", "AUDITAR_BITACORA", "REVOCAR_TOKEN"
        }, Arrays.stream(AccionProtocolo.values()).map(Enum::name).toArray(String[]::new));
    }
}

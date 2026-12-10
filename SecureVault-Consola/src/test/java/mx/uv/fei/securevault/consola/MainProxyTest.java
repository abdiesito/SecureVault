package mx.uv.fei.securevault.consola;

import java.net.ServerSocket;
import java.util.Collections;
import java.util.Map;
import org.junit.Test;

import static org.junit.Assert.*;

public class MainProxyTest {

    @Test
    public void rechazaElArranqueSinCredencialesAntesDeAbrirUnPuerto() {
        assertThrows(IllegalArgumentException.class, () -> MainProxy.configurar(Collections.emptyMap()));
    }

    @Test
    public void arrancaLaConsolaConElPuertoConfigurado() throws Exception {
        int puerto;
        try (ServerSocket reserva = SoporteProxy.listener()) {
            puerto = reserva.getLocalPort();
        }
        Map<String, String> entorno = SoporteProxy.entorno();
        entorno.put("SECUREVAULT_PROXY_PORT", String.valueOf(puerto));
        try (ServidorProxyTcp servidor = MainProxy.configurar(entorno)) {
            assertEquals(puerto, servidor.puertoLocal());
        }
    }
}

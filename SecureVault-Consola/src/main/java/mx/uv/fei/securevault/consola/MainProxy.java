package mx.uv.fei.securevault.consola;

import java.io.IOException;
import java.util.Map;

public final class MainProxy {

    private MainProxy() {
    }

    public static void main(String[] args) throws IOException {
        try (ServidorProxyTcp servidor = configurar(System.getenv())) {
            servidor.servir();
        }
    }

    static ServidorProxyTcp configurar(Map<String, String> entorno) throws IOException {
        ConfiguracionProxy configuracion = ConfiguracionProxy.desdeEntorno(entorno);
        PuenteProxyCore puente = new PuenteProxyCore(configuracion);
        return new ServidorProxyTcp(configuracion.getHostEscucha(), configuracion.getPuertoCliente(), puente::reenviar);
    }
}

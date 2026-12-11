package mx.uv.fei.securevault.cliente;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javafx.application.Application;
import javafx.scene.Parent;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class MainClienteTest {
    @Test
    public void exponeElPuntoDeArranquePublicoDeJavaFx() throws ReflectiveOperationException {
        Application aplicacion = MainCliente.class.getConstructor().newInstance();
        assertEquals(MainCliente.class, aplicacion.getClass());

        Method entrada = MainCliente.class.getMethod("main", String[].class);
        assertTrue(Modifier.isStatic(entrada.getModifiers()));
        assertEquals(void.class, entrada.getReturnType());
    }

    /** CU-01: sin llaves configuradas se explica qué falta; con ellas se abre el inicio de sesión. */
    @Test
    public void arrancaEnElInicioDeSesionOExplicaLaConfiguracion() throws Exception {
        String llave = Base64.getEncoder()
                .encodeToString(new FirmaDigitalRsa().generarLlaves().getPublic().getEncoded());
        Map<String, String> entorno = new HashMap<>();
        FxDePrueba.enFx(() -> {
            Parent[] raiz = new Parent[1];
            MainCliente.arrancar(entorno, nueva -> raiz[0] = nueva, null);
            assertTrue(FxDePrueba.texto(raiz[0], "lblMensaje").contains("SECUREVAULT_CLIENT_PROXY_PUBLIC_KEY"));

            entorno.put("SECUREVAULT_CLIENT_PROXY_PUBLIC_KEY", llave);
            entorno.put("SECUREVAULT_CLIENT_CORE_LOGIN_PUBLIC_KEY", llave);
            MainCliente.arrancar(entorno, nueva -> raiz[0] = nueva, null);
            assertNotNull(FxDePrueba.buscar(raiz[0], "btnIngresar"));
            return null;
        });
    }
}

package mx.uv.fei.securevault.cliente.controlador;

import static mx.uv.fei.securevault.cliente.FxDePrueba.buscar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.enFx;
import static mx.uv.fei.securevault.cliente.FxDePrueba.pulsar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.texto;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import mx.uv.fei.securevault.cliente.FxDePrueba;
import mx.uv.fei.securevault.cliente.vista.TecladoVirtual;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import org.junit.Test;

/** RF-01, RNF-06, CU-01. */
public class InicioSesionFXMLControllerTest {

    private static Button capturar(EscenarioDePrueba escenario) {
        escenario.navegador.mostrarLogin("");
        Button entrar = buscar(escenario.raiz, "btnIngresar");
        assertTrue(entrar.isDisable());
        FxDePrueba.<TextField>buscar(escenario.raiz, "txtUsuario").setText("ana");
        pulsar(buscar(escenario.raiz, "tvContrasena"), "clave");
        pulsar(buscar(escenario.raiz, "tvPin"), "123456");
        assertFalse(entrar.isDisable());
        return entrar;
    }

    @Test
    public void habilitaElBotonSoloConTodoCapturadoYEntra() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.respuestas.put(AccionProtocolo.LOGIN_MFA, EscenarioDePrueba.token("AUDITOR"));

            capturar(escenario).fire();

            assertEquals("Auditor · usuario 5", texto(escenario.raiz, "lblIdentidad"));
            return null;
        });
    }

    @Test
    public void unRechazoExplicaYVaciaLosSecretos() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.respuestas.put(AccionProtocolo.LOGIN_MFA, EscenarioDePrueba.fallo(401));

            Button entrar = capturar(escenario);
            entrar.fire();

            assertEquals("Usuario, contraseña o PIN incorrectos.", texto(escenario.raiz, "lblMensaje"));
            TecladoVirtual pin = buscar(escenario.raiz, "tvPin");
            assertEquals(0, pin.cantidadProperty().get());
            assertTrue(entrar.isDisable());
            return null;
        });
    }
}

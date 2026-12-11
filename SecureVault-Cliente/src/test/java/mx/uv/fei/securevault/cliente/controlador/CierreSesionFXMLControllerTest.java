package mx.uv.fei.securevault.cliente.controlador;

import static mx.uv.fei.securevault.cliente.FxDePrueba.buscar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.enFx;
import static mx.uv.fei.securevault.cliente.FxDePrueba.texto;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import mx.uv.fei.securevault.cliente.FxDePrueba;
import javafx.scene.control.Button;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import org.junit.Test;

/** RF-07, CU-06. */
public class CierreSesionFXMLControllerTest {

    @Test
    public void cierraSesionRevocandoElToken() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.entrar("AUDITOR");

            FxDePrueba.<Button>buscar(escenario.raiz, "btnCerrarSesion").fire();

            assertEquals(AccionProtocolo.REVOCAR_TOKEN, escenario.enviadas.get(0).getAccion());
            assertEquals("Sesión cerrada.", texto(escenario.raiz, "lblMensaje"));
            assertNull(escenario.navegador.sesion());
            return null;
        });
    }

    @Test
    public void avisaSiElServidorNoConfirmaElCierre() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.entrar("AUDITOR");
            escenario.respuestas.put(AccionProtocolo.REVOCAR_TOKEN, EscenarioDePrueba.fallo(503));

            FxDePrueba.<Button>buscar(escenario.raiz, "btnCerrarSesion").fire();

            assertEquals("Saliste, pero el servidor no confirmó el cierre.", texto(escenario.raiz, "lblMensaje"));
            return null;
        });
    }
}

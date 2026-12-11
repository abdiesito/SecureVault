package mx.uv.fei.securevault.cliente.controlador;

import static mx.uv.fei.securevault.cliente.FxDePrueba.buscar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.enFx;
import static mx.uv.fei.securevault.cliente.FxDePrueba.pulsar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.texto;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import mx.uv.fei.securevault.cliente.FxDePrueba;
import java.util.Collections;
import java.util.UUID;

import javafx.scene.control.Button;
import javafx.scene.control.ListView;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import org.junit.Test;

/** RF-03, RF-04, RNF-08, CU-03, CU-04. */
public class AutorizacionOrdenesFXMLControllerTest {

    private static final String ID = "11111111-2222-3333-4444-555555555555";

    private static EscenarioDePrueba conOrdenElegida() throws Exception {
        EscenarioDePrueba escenario = new EscenarioDePrueba();
        escenario.respuestas.put(AccionProtocolo.LISTAR_ORDENES, EscenarioDePrueba.ok("[\"" + ID + "\"]"));
        escenario.entrar("AUTORIZADOR");
        escenario.respuestas.put(AccionProtocolo.LISTAR_ORDENES, EscenarioDePrueba.ok("{\"id\":\"" + ID
                + "\",\"solicitanteId\":4,\"cuentaBeneficiario\":\"012345678901234567\",\"monto\":10.5,"
                + "\"descripcion\":\"Pago de prueba\",\"hashDocumento\":\""
                + String.join("", Collections.nCopies(64, "a"))
                + "\",\"firma\":\"AQID\",\"estado\":\"PENDIENTE\"}"));
        FxDePrueba.<ListView<UUID>>buscar(escenario.raiz, "lvOrdenes").getSelectionModel().select(0);
        escenario.navegador.firma().set(escenario.llaves.getPrivate());
        pulsar(buscar(escenario.raiz, "tvPin"), "123456");
        escenario.enviadas.clear();
        return escenario;
    }

    @Test
    public void autorizaTrasConfirmar() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = conOrdenElegida();
            assertTrue(texto(escenario.raiz, "lblDetalle").contains("012345678901234567"));
            Button autorizar = buscar(escenario.raiz, "btnAutorizar");

            autorizar.fire();

            assertEquals("¿Autorizar el pago de $10.50 a la cuenta 012345678901234567?",
                    escenario.preguntas.get(0));
            assertEquals(AccionProtocolo.RESOLVER_ORDEN, escenario.enviadas.get(0).getAccion());
            assertEquals("Orden autorizada.", texto(escenario.raiz, "lblMensaje"));
            assertTrue(FxDePrueba.<ListView<UUID>>buscar(escenario.raiz, "lvOrdenes").getItems().isEmpty());
            assertTrue(autorizar.isDisable());
            return null;
        });
    }

    @Test
    public void siSeCancelaNoEnviaNada() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = conOrdenElegida();
            escenario.confirmar = false;
            Button rechazar = buscar(escenario.raiz, "btnRechazar");

            rechazar.fire();

            assertTrue(escenario.enviadas.isEmpty());
            return null;
        });
    }
}

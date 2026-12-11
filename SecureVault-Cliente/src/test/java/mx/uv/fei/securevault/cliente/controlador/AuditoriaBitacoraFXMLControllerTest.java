package mx.uv.fei.securevault.cliente.controlador;

import static mx.uv.fei.securevault.cliente.FxDePrueba.buscar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.enFx;
import static mx.uv.fei.securevault.cliente.FxDePrueba.texto;
import static org.junit.Assert.assertEquals;

import javafx.scene.control.Button;
import javafx.scene.control.ListView;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import org.junit.Test;

/** RF-05, RNF-09, CU-05. */
public class AuditoriaBitacoraFXMLControllerTest {

    @Test
    public void muestraLosEventosYLaPrimeraRuptura() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.respuestas.put(AccionProtocolo.CONSULTAR_BITACORA, EscenarioDePrueba.ok(
                    "[{\"id_evento\":1,\"fecha\":\"f\",\"accion\":\"LOGIN\",\"detalle\":\"d\"}]"));
            escenario.respuestas.put(AccionProtocolo.AUDITAR_BITACORA,
                    EscenarioDePrueba.ok("{\"integra\":false,\"id_evento\":7}"));
            escenario.entrar("AUDITOR");
            Button consultar = buscar(escenario.raiz, "btnConsultar");
            Button verificar = buscar(escenario.raiz, "btnVerificar");

            consultar.fire();
            verificar.fire();

            ListView<String> eventos = buscar(escenario.raiz, "lvEventos");
            assertEquals(1, eventos.getItems().size());
            assertEquals("Cadena rota: el primer registro alterado es el #7.",
                    texto(escenario.raiz, "lblResultado"));
            escenario.respuestas.put(AccionProtocolo.AUDITAR_BITACORA,
                    EscenarioDePrueba.ok("{\"integra\":true}"));
            verificar.fire();
            assertEquals("Cadena íntegra. Sin punto de control externo no se detecta "
                    + "un recorte del final.", texto(escenario.raiz, "lblResultado"));
            return null;
        });
    }
}

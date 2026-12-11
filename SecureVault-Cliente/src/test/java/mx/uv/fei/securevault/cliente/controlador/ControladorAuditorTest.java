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
public class ControladorAuditorTest {

    @Test
    public void muestraLosEventosYLaPrimeraRuptura() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.respuestas.put(AccionProtocolo.CONSULTAR_BITACORA, EscenarioDePrueba.ok(
                    "[{\"id_evento\":1,\"fecha\":\"f\",\"accion\":\"LOGIN\",\"detalle\":\"d\"}]"));
            escenario.respuestas.put(AccionProtocolo.AUDITAR_BITACORA,
                    EscenarioDePrueba.ok("{\"integra\":false,\"id_evento\":7}"));
            escenario.entrar("AUDITOR");
            Button consultar = buscar(escenario.raiz, "consultar");
            Button verificar = buscar(escenario.raiz, "verificar");

            consultar.fire();
            verificar.fire();

            ListView<String> eventos = buscar(escenario.raiz, "eventos");
            assertEquals(1, eventos.getItems().size());
            assertEquals("Cadena rota: el primer registro alterado es el #7.",
                    texto(escenario.raiz, "resultado"));
            escenario.respuestas.put(AccionProtocolo.AUDITAR_BITACORA,
                    EscenarioDePrueba.ok("{\"integra\":true}"));
            verificar.fire();
            assertEquals("Cadena íntegra.", texto(escenario.raiz, "resultado"));
            return null;
        });
    }
}

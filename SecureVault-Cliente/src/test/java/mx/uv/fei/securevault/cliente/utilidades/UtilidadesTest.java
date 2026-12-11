package mx.uv.fei.securevault.cliente.utilidades;

import static mx.uv.fei.securevault.cliente.FxDePrueba.enFx;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import org.junit.Test;

/** CU-04, D-005c: confirmar antes de resolver. */
public class UtilidadesTest {

    @Test
    public void laConfirmacionOfreceCancelarYMuestraLaPregunta() throws Exception {
        enFx(() -> {
            Alert alerta = Utilidades.crearConfirmacion(null, "¿Autorizar?");

            assertEquals("¿Autorizar?", alerta.getContentText());
            assertNull(alerta.getHeaderText());
            assertEquals(ButtonBar.ButtonData.OK_DONE, alerta.getButtonTypes().get(0).getButtonData());
            assertEquals("Cancelar", alerta.getButtonTypes().get(1).getText());
            return null;
        });
    }
}

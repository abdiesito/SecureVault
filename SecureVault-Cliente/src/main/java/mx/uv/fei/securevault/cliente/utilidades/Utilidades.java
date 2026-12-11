package mx.uv.fei.securevault.cliente.utilidades;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/** Diálogos comunes de la interfaz. D-005c. */
public final class Utilidades {

    private Utilidades() {
    }

    public static boolean mostrarConfirmacion(Window ventana, String pregunta) {
        Alert alerta = crearConfirmacion(ventana, pregunta);
        return alerta.showAndWait().orElse(null) == alerta.getButtonTypes().get(0);
    }

    static Alert crearConfirmacion(Window ventana, String pregunta) {
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION, pregunta,
                new ButtonType("Confirmar", ButtonBar.ButtonData.OK_DONE),
                new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE));
        alerta.initOwner(ventana);
        alerta.setTitle("SecureVault");
        alerta.setHeaderText(null);
        return alerta;
    }
}

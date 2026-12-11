package mx.uv.fei.securevault.cliente.controlador;

import java.net.URL;
import java.util.ResourceBundle;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Label;
import mx.uv.fei.securevault.cliente.modelo.pojo.Sesion;

/** Identidad visible y cierre de sesión. RF-07, CU-06. */
public final class CierreSesionFXMLController implements Initializable {

    private final Navegador navegador;

    @FXML
    private Label lblIdentidad;

    public CierreSesionFXMLController(Navegador navegador) {
        this.navegador = navegador;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        Sesion sesion = navegador.sesion();
        String rol;
        switch (sesion.getRol()) {
            case OPERADOR:
                rol = "Operador";
                break;
            case AUTORIZADOR:
                rol = "Supervisor";
                break;
            default:
                rol = "Auditor";
        }
        lblIdentidad.setText(rol + " · usuario " + sesion.getId().getValor());
    }

    @FXML
    private void handleBtnCerrarSesion(ActionEvent event) {
        navegador.salir();
    }
}

package mx.uv.fei.securevault.cliente.controlador;

import java.net.URL;
import java.util.ResourceBundle;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;

/** Consulta y verificación de la bitácora. RF-05, CU-05. */
public final class AuditoriaBitacoraFXMLController implements Initializable {

    private final Navegador navegador;

    @FXML
    private VBox vbContenido;
    @FXML
    private Label lblResultado;
    @FXML
    private Label lblMensaje;
    @FXML
    private ListView<String> lvEventos;

    public AuditoriaBitacoraFXMLController(Navegador navegador) {
        this.navegador = navegador;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        lblResultado.setText("");
    }

    @FXML
    private void handleBtnConsultar(ActionEvent event) {
        navegador.ejecutar(vbContenido, lblMensaje, "Consultando la bitácora",
                () -> navegador.auditoria().consultar(navegador.sesion()),
                eventos -> lvEventos.getItems().setAll(eventos));
    }

    @FXML
    private void handleBtnVerificar(ActionEvent event) {
        lblResultado.setText("");
        navegador.ejecutar(vbContenido, lblMensaje, "Verificando la cadena",
                () -> navegador.auditoria().verificar(navegador.sesion()),
                ruptura -> Navegador.informar(lblResultado, ruptura.isPresent()
                        ? "Cadena rota: el primer registro alterado es el #" + ruptura.getAsLong() + "."
                        : "Cadena íntegra. Sin punto de control externo no se detecta un recorte del final.",
                        ruptura.isPresent()));
    }
}

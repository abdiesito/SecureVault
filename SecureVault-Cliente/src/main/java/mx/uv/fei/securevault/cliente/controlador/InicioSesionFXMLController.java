package mx.uv.fei.securevault.cliente.controlador;

import java.net.URL;
import java.util.ResourceBundle;
import javafx.beans.binding.Bindings;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import mx.uv.fei.securevault.cliente.utilidades.CifradoCoreUtil;
import mx.uv.fei.securevault.cliente.vista.TecladoVirtual;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;

/** Inicio de sesión con usuario, contraseña y PIN. RF-01, CU-01. */
public final class InicioSesionFXMLController implements Initializable {

    private final Navegador navegador;

    @FXML
    private VBox vbContenido;
    @FXML
    private Label lblUsuario;
    @FXML
    private TextField txtUsuario;
    @FXML
    private TecladoVirtual tvContrasena;
    @FXML
    private TecladoVirtual tvPin;
    @FXML
    private Button btnIngresar;
    @FXML
    private Label lblMensaje;

    public InicioSesionFXMLController(Navegador navegador) {
        this.navegador = navegador;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        lblUsuario.setLabelFor(txtUsuario);
        btnIngresar.disableProperty().bind(Bindings.createBooleanBinding(
                () -> !CifradoCoreUtil.usuarioValido(txtUsuario.getText())
                        || tvContrasena.cantidadProperty().get() == 0 || tvPin.cantidadProperty().get() != 6,
                txtUsuario.textProperty(), tvContrasena.cantidadProperty(), tvPin.cantidadProperty()));
    }

    @FXML
    private void handleBtnIngresar(ActionEvent event) {
        String usuario = txtUsuario.getText();
        char[] contrasena = tvContrasena.tomar();
        PinMfa pin = tvPin.tomarPin();
        navegador.ejecutar(vbContenido, lblMensaje, "Verificando",
                () -> navegador.sesiones().iniciar(usuario, contrasena, pin), navegador::abrir);
    }
}

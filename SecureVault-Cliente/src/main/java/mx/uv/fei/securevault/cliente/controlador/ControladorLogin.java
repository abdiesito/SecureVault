package mx.uv.fei.securevault.cliente.controlador;

import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import mx.uv.fei.securevault.cliente.modelo.SobreCore;
import mx.uv.fei.securevault.cliente.vista.TecladoVirtual;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;

/** Inicio de sesión con usuario, contraseña y PIN. RF-01, CU-01. */
public final class ControladorLogin {

    private final Navegador navegador;

    @FXML
    private VBox contenido;
    @FXML
    private Label etiquetaUsuario;
    @FXML
    private TextField usuario;
    @FXML
    private TecladoVirtual contrasena;
    @FXML
    private TecladoVirtual pin;
    @FXML
    private Button entrar;
    @FXML
    private Label mensaje;

    public ControladorLogin(Navegador navegador) {
        this.navegador = navegador;
    }

    @FXML
    private void initialize() {
        etiquetaUsuario.setLabelFor(usuario);
        entrar.disableProperty().bind(Bindings.createBooleanBinding(
                () -> !SobreCore.usuarioValido(usuario.getText()) || contrasena.cantidadProperty().get() == 0
                        || pin.cantidadProperty().get() != 6,
                usuario.textProperty(), contrasena.cantidadProperty(), pin.cantidadProperty()));
    }

    @FXML
    private void entrar() {
        String nombre = usuario.getText();
        char[] clave = contrasena.tomar();
        PinMfa codigo = pin.tomarPin();
        navegador.ejecutar(contenido, mensaje, "Verificando",
                () -> navegador.sesiones().iniciar(nombre, clave, codigo), navegador::abrir);
    }
}

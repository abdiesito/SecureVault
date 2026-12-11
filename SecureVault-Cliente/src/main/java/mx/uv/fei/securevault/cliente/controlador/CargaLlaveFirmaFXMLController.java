package mx.uv.fei.securevault.cliente.controlador;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.security.GeneralSecurityException;
import java.util.ResourceBundle;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import mx.uv.fei.securevault.cliente.utilidades.GestorLlaves;
import mx.uv.fei.securevault.cliente.vista.TecladoVirtual;

/** Carga de la llave privada de firma. RF-01, D-006c. */
public final class CargaLlaveFirmaFXMLController implements Initializable {

    private final Navegador navegador;
    private final ObjectProperty<File> archivo = new SimpleObjectProperty<>();

    @FXML
    private Label lblEstadoLlave;
    @FXML
    private VBox vbLlave;
    @FXML
    private Label lblNombreLlave;
    @FXML
    private TecladoVirtual tvClaveLlave;
    @FXML
    private Button btnCargarLlave;
    @FXML
    private Label lblMensajeLlave;

    public CargaLlaveFirmaFXMLController(Navegador navegador) {
        this.navegador = navegador;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        lblEstadoLlave.setText("Llave de firma sin cargar.");
        vbLlave.managedProperty().bind(vbLlave.visibleProperty());
        btnCargarLlave.disableProperty().bind(Bindings.createBooleanBinding(
                () -> archivo.get() == null || tvClaveLlave.cantidadProperty().get() == 0,
                archivo, tvClaveLlave.cantidadProperty()));
        navegador.firma().addListener((origen, anterior, llave) -> {
            vbLlave.setVisible(llave == null);
            lblEstadoLlave.setText(llave == null ? "Llave de firma sin cargar." : "Llave de firma cargada.");
        });
    }

    @FXML
    private void handleBtnElegirLlave(ActionEvent event) {
        File elegido = navegador.elegirArchivo("Elige tu llave de firma");
        if (elegido != null) {
            archivo.set(elegido);
            lblNombreLlave.setText(elegido.getName());
        }
    }

    @FXML
    private void handleBtnCargarLlave(ActionEvent event) {
        File elegido = archivo.get();
        char[] contrasena = tvClaveLlave.tomar();
        navegador.ejecutar(vbLlave, lblMensajeLlave, "Abriendo la llave", () -> {
            try {
                return GestorLlaves.cargarFirma(elegido.toPath(), contrasena);
            } catch (IOException | GeneralSecurityException cerrada) {
                throw new IllegalArgumentException(
                        "No se pudo abrir la llave. Revisa la contraseña y el archivo.", cerrada);
            }
        }, navegador.firma()::set);
    }
}

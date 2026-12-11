package mx.uv.fei.securevault.cliente.controlador;

import java.io.File;
import java.io.IOException;
import java.security.GeneralSecurityException;

import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import mx.uv.fei.securevault.cliente.modelo.GestorLlaves;
import mx.uv.fei.securevault.cliente.vista.TecladoVirtual;

/** Carga de la llave privada de firma. RF-01, D-006c. */
public final class ControladorLlave {

    private final Navegador navegador;
    private final ObjectProperty<File> archivo = new SimpleObjectProperty<>();

    @FXML
    private Label estadoLlave;
    @FXML
    private VBox panelLlave;
    @FXML
    private Label nombreLlave;
    @FXML
    private TecladoVirtual claveLlave;
    @FXML
    private Button cargarLlave;
    @FXML
    private Label mensajeLlave;

    public ControladorLlave(Navegador navegador) {
        this.navegador = navegador;
    }

    @FXML
    private void initialize() {
        estadoLlave.setText("Llave de firma sin cargar.");
        panelLlave.managedProperty().bind(panelLlave.visibleProperty());
        cargarLlave.disableProperty().bind(Bindings.createBooleanBinding(
                () -> archivo.get() == null || claveLlave.cantidadProperty().get() == 0,
                archivo, claveLlave.cantidadProperty()));
        navegador.firma().addListener((origen, anterior, llave) -> {
            panelLlave.setVisible(llave == null);
            estadoLlave.setText(llave == null ? "Llave de firma sin cargar." : "Llave de firma cargada.");
        });
    }

    @FXML
    private void elegir() {
        File elegido = navegador.elegirArchivo("Elige tu llave de firma");
        if (elegido != null) {
            archivo.set(elegido);
            nombreLlave.setText(elegido.getName());
        }
    }

    @FXML
    private void cargar() {
        File elegido = archivo.get();
        char[] clave = claveLlave.tomar();
        navegador.ejecutar(panelLlave, mensajeLlave, "Abriendo la llave", () -> {
            try {
                return GestorLlaves.cargarFirma(elegido.toPath(), clave);
            } catch (IOException | GeneralSecurityException cerrada) {
                throw new IllegalArgumentException(
                        "No se pudo abrir la llave. Revisa la contraseña y el archivo.", cerrada);
            }
        }, navegador.firma()::set);
    }
}

package mx.uv.fei.securevault.cliente.controlador;

import java.net.URL;
import java.util.ResourceBundle;
import java.util.UUID;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import mx.uv.fei.securevault.cliente.modelo.pojo.Orden;
import mx.uv.fei.securevault.cliente.vista.TecladoVirtual;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;

/** Revisión y resolución de órdenes pendientes. RF-03, RF-04. */
public final class AutorizacionOrdenesFXMLController implements Initializable {

    private final Navegador navegador;
    private Orden ordenElegida;

    @FXML
    private VBox vbContenido;
    @FXML
    private Label lblMensajeLista;
    @FXML
    private ListView<UUID> lvOrdenes;
    @FXML
    private Label lblDetalle;
    @FXML
    private TecladoVirtual tvPin;
    @FXML
    private Label lblAyuda;
    @FXML
    private Button btnAutorizar;
    @FXML
    private Button btnRechazar;
    @FXML
    private Label lblMensaje;

    public AutorizacionOrdenesFXMLController(Navegador navegador) {
        this.navegador = navegador;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        lvOrdenes.getSelectionModel().selectedItemProperty()
                .addListener((origen, anterior, id) -> consultarOrden(id));
        tvPin.cantidadProperty().addListener((origen, anterior, nuevo) -> validarResolucion());
        navegador.firma().addListener((origen, anterior, llave) -> validarResolucion());
        validarResolucion();
        cargarOrdenes();
    }

    @FXML
    private void handleBtnActualizar(ActionEvent event) {
        cargarOrdenes();
    }

    @FXML
    private void handleBtnAutorizar(ActionEvent event) {
        resolverOrden(true);
    }

    @FXML
    private void handleBtnRechazar(ActionEvent event) {
        resolverOrden(false);
    }

    private void cargarOrdenes() {
        lvOrdenes.getSelectionModel().clearSelection();
        navegador.ejecutar(vbContenido, lblMensajeLista, "Consultando órdenes",
                () -> navegador.ordenes().listar(navegador.sesion()), ids -> {
                    lvOrdenes.getItems().setAll(ids);
                    lblMensajeLista.setText(ids.isEmpty() ? "No hay órdenes pendientes." : "");
                });
    }

    private void consultarOrden(UUID id) {
        ordenElegida = null;
        lblDetalle.setText("");
        validarResolucion();
        if (id != null) {
            navegador.ejecutar(vbContenido, lblMensajeLista, "Consultando la orden",
                    () -> navegador.ordenes().consultar(navegador.sesion(), id), (Orden orden) -> {
                        ordenElegida = orden;
                        lblDetalle.setText(orden.getResumen()
                                + "\nFirma del solicitante: verificada por el servidor.");
                        validarResolucion();
                    });
        }
    }

    private void resolverOrden(boolean aprobar) {
        Orden orden = ordenElegida;
        if (!navegador.confirmar("¿" + (aprobar ? "Autorizar" : "Rechazar") + " el pago de $"
                + orden.getMonto().toPlainString() + " a la cuenta " + orden.getCuenta() + "?")) {
            return;
        }
        PinMfa pin = tvPin.tomarPin();
        navegador.ejecutar(vbContenido, lblMensaje, "Firmando la resolución", () -> {
            navegador.ordenes().resolver(navegador.sesion(), orden, aprobar, navegador.firma().get(), pin);
            return null;
        }, nada -> {
            lvOrdenes.getSelectionModel().clearSelection();
            lvOrdenes.getItems().remove(orden.getId());
            Navegador.informar(lblMensaje, aprobar ? "Orden autorizada." : "Orden rechazada.", false);
        });
    }

    private void validarResolucion() {
        String error = "";
        if (ordenElegida == null) {
            error = "Elige una orden de la lista.";
        } else if (navegador.firma().get() == null) {
            error = "Carga tu llave de firma.";
        } else if (tvPin.cantidadProperty().get() != 6) {
            error = "Captura tu PIN. Si acabas de iniciar sesión, espera al siguiente código.";
        }
        lblAyuda.setText(error);
        btnAutorizar.setDisable(!error.isEmpty());
        btnRechazar.setDisable(!error.isEmpty());
    }
}

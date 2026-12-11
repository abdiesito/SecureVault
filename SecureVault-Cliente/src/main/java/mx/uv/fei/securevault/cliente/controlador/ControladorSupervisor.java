package mx.uv.fei.securevault.cliente.controlador;

import java.util.UUID;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import mx.uv.fei.securevault.cliente.modelo.ServicioOrdenes;
import mx.uv.fei.securevault.cliente.vista.TecladoVirtual;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;

/** Revisión y resolución de órdenes pendientes. RF-03, RF-04, CU-03, CU-04. */
public final class ControladorSupervisor {

    private final Navegador navegador;
    private ServicioOrdenes.Orden orden;

    @FXML
    private VBox contenido;
    @FXML
    private Label mensajeLista;
    @FXML
    private ListView<UUID> ordenes;
    @FXML
    private Label detalle;
    @FXML
    private TecladoVirtual pin;
    @FXML
    private Label ayuda;
    @FXML
    private Button autorizar;
    @FXML
    private Button rechazar;
    @FXML
    private Label mensaje;

    public ControladorSupervisor(Navegador navegador) {
        this.navegador = navegador;
    }

    @FXML
    private void initialize() {
        ordenes.getSelectionModel().selectedItemProperty().addListener((origen, anterior, id) -> consultar(id));
        pin.cantidadProperty().addListener((origen, anterior, nuevo) -> revisar());
        navegador.firma().addListener((origen, anterior, llave) -> revisar());
        revisar();
        actualizar();
    }

    @FXML
    private void actualizar() {
        ordenes.getSelectionModel().clearSelection();
        navegador.ejecutar(contenido, mensajeLista, "Consultando órdenes",
                () -> navegador.ordenes().listar(navegador.sesion()), ids -> {
                    ordenes.getItems().setAll(ids);
                    mensajeLista.setText(ids.isEmpty() ? "No hay órdenes pendientes." : "");
                });
    }

    @FXML
    private void autorizar() {
        resolver(true);
    }

    @FXML
    private void rechazar() {
        resolver(false);
    }

    private void resolver(boolean aprobar) {
        ServicioOrdenes.Orden elegida = orden;
        if (!navegador.confirmar("¿" + (aprobar ? "Autorizar" : "Rechazar") + " el pago de $"
                + elegida.monto.toPlainString() + " a la cuenta " + elegida.cuenta + "?")) {
            return;
        }
        PinMfa codigo = pin.tomarPin();
        navegador.ejecutar(contenido, mensaje, "Firmando la resolución", () -> {
            navegador.ordenes().resolver(navegador.sesion(), elegida, aprobar, navegador.firma().get(), codigo);
            return null;
        }, nada -> {
            ordenes.getSelectionModel().clearSelection();
            ordenes.getItems().remove(elegida.id);
            Navegador.informar(mensaje, aprobar ? "Orden autorizada." : "Orden rechazada.", false);
        });
    }

    private void consultar(UUID id) {
        orden = null;
        detalle.setText("");
        revisar();
        if (id != null) {
            navegador.ejecutar(contenido, mensajeLista, "Consultando la orden",
                    () -> navegador.ordenes().consultar(navegador.sesion(), id), recibida -> {
                        orden = recibida;
                        detalle.setText(ControladorOperador.resumen(recibida)
                                + "\nFirma del solicitante: verificada por el servidor.");
                        revisar();
                    });
        }
    }

    private void revisar() {
        String falta = "";
        if (orden == null) {
            falta = "Elige una orden de la lista.";
        } else if (navegador.firma().get() == null) {
            falta = "Carga tu llave de firma.";
        } else if (pin.cantidadProperty().get() != 6) {
            falta = "Captura tu PIN. Si acabas de iniciar sesión, espera al siguiente código.";
        }
        ayuda.setText(falta);
        autorizar.setDisable(!falta.isEmpty());
        rechazar.setDisable(!falta.isEmpty());
    }
}

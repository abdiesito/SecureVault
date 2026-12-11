package mx.uv.fei.securevault.cliente.controlador;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URL;
import java.util.ResourceBundle;
import java.util.UUID;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import mx.uv.fei.securevault.cliente.modelo.pojo.Orden;
import mx.uv.fei.securevault.cliente.modelo.pojo.RespaldoDocumento;
import mx.uv.fei.securevault.protocolo.dominio.CuentaBeneficiario;
import mx.uv.fei.securevault.protocolo.dominio.DescripcionOrden;
import mx.uv.fei.securevault.protocolo.dominio.MontoOrden;

/** Registro firmado de órdenes y consulta de las propias. RF-02, CU-02. */
public final class RegistroOrdenesFXMLController implements Initializable {

    private final Navegador navegador;
    private RespaldoDocumento respaldo;
    /** Se conserva hasta el éxito para que reintentar no duplique la orden. */
    private UUID idPendiente = UUID.randomUUID();

    @FXML
    private VBox vbContenido;
    @FXML
    private Label lblCuenta;
    @FXML
    private TextField tfCuentaDestino;
    @FXML
    private Label lblMonto;
    @FXML
    private TextField tfMonto;
    @FXML
    private Label lblDescripcion;
    @FXML
    private TextField tfDescripcion;
    @FXML
    private Label lblNombreRespaldo;
    @FXML
    private Label lblAyuda;
    @FXML
    private Button btnRegistrar;
    @FXML
    private Label lblMensaje;
    @FXML
    private Label lblMensajeLista;
    @FXML
    private ListView<UUID> lvOrdenes;
    @FXML
    private Label lblDetalle;

    public RegistroOrdenesFXMLController(Navegador navegador) {
        this.navegador = navegador;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        lblCuenta.setLabelFor(tfCuentaDestino);
        lblMonto.setLabelFor(tfMonto);
        lblDescripcion.setLabelFor(tfDescripcion);
        for (TextField campo : new TextField[] {tfCuentaDestino, tfMonto, tfDescripcion}) {
            campo.textProperty().addListener((origen, anterior, nuevo) -> registrarCambio());
        }
        navegador.firma().addListener((origen, anterior, llave) -> validarFormulario());
        lvOrdenes.getSelectionModel().selectedItemProperty()
                .addListener((origen, anterior, id) -> consultarOrden(id));
        validarFormulario();
        cargarOrdenes();
    }

    @FXML
    private void handleBtnActualizar(ActionEvent event) {
        cargarOrdenes();
    }

    @FXML
    private void handleBtnElegirRespaldo(ActionEvent event) {
        File elegido = navegador.elegirArchivo("Elige el documento de respaldo");
        if (elegido == null) {
            return;
        }
        try {
            respaldo = RespaldoDocumento.desde(elegido.toPath());
            lblNombreRespaldo.setText(elegido.getName());
            Navegador.informar(lblMensaje, "", false);
        } catch (IOException ilegible) {
            Navegador.informar(lblMensaje, "No se pudo leer el documento. Elige otro.", true);
        } catch (IllegalArgumentException fueraDeTamano) {
            Navegador.informar(lblMensaje, fueraDeTamano.getMessage(), true);
        }
        registrarCambio();
    }

    @FXML
    private void handleBtnRegistrar(ActionEvent event) {
        UUID id = idPendiente;
        CuentaBeneficiario cuenta = new CuentaBeneficiario(tfCuentaDestino.getText());
        MontoOrden monto = new MontoOrden(new BigDecimal(tfMonto.getText()));
        DescripcionOrden descripcion = new DescripcionOrden(tfDescripcion.getText());
        RespaldoDocumento documento = respaldo;
        navegador.ejecutar(vbContenido, lblMensaje, "Firmando y registrando", () -> {
            navegador.ordenes().registrar(navegador.sesion(), id, cuenta, monto, descripcion, documento,
                    navegador.firma().get());
            return null;
        }, nada -> {
            limpiarCampos();
            Navegador.informar(lblMensaje, "Orden registrada.", false);
            cargarOrdenes();
        });
    }

    private void cargarOrdenes() {
        lblDetalle.setText("");
        navegador.ejecutar(vbContenido, lblMensajeLista, "Consultando órdenes",
                () -> navegador.ordenes().listar(navegador.sesion()), ids -> {
                    lvOrdenes.getItems().setAll(ids);
                    lblMensajeLista.setText(ids.isEmpty() ? "Aún no tienes órdenes." : "");
                });
    }

    private void consultarOrden(UUID id) {
        lblDetalle.setText("");
        if (id != null) {
            navegador.ejecutar(vbContenido, lblMensajeLista, "Consultando la orden",
                    () -> navegador.ordenes().consultar(navegador.sesion(), id),
                    (Orden orden) -> lblDetalle.setText(orden.getResumen()));
        }
    }

    private void limpiarCampos() {
        tfCuentaDestino.clear();
        tfMonto.clear();
        tfDescripcion.clear();
        respaldo = null;
        lblNombreRespaldo.setText("Sin documento");
        registrarCambio();
    }

    private void registrarCambio() {
        idPendiente = UUID.randomUUID();
        validarFormulario();
    }

    private void validarFormulario() {
        String error = obtenerError();
        lblAyuda.setText(error);
        btnRegistrar.setDisable(!error.isEmpty());
    }

    private String obtenerError() {
        if (navegador.firma().get() == null) {
            return "Carga tu llave de firma.";
        }
        if (!tfCuentaDestino.getText().matches("[0-9]{18}")) {
            return "La cuenta debe tener 18 dígitos.";
        }
        try {
            new MontoOrden(new BigDecimal(tfMonto.getText()));
        } catch (IllegalArgumentException invalido) {
            return "Escribe un monto mayor que 0 con hasta dos decimales.";
        }
        try {
            new DescripcionOrden(tfDescripcion.getText());
        } catch (IllegalArgumentException invalida) {
            return "La descripción necesita de 5 a 250 caracteres.";
        }
        return respaldo == null ? "Elige el documento de respaldo." : "";
    }
}

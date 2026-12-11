package mx.uv.fei.securevault.cliente.controlador;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.UUID;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import mx.uv.fei.securevault.cliente.modelo.RespaldoDocumento;
import mx.uv.fei.securevault.cliente.modelo.ServicioOrdenes;
import mx.uv.fei.securevault.protocolo.dominio.CuentaBeneficiario;
import mx.uv.fei.securevault.protocolo.dominio.DescripcionOrden;
import mx.uv.fei.securevault.protocolo.dominio.MontoOrden;

/** Registro firmado de órdenes y consulta de las propias. RF-02, CU-02. */
public final class ControladorOperador {

    private final Navegador navegador;
    private RespaldoDocumento respaldo;
    /** Se conserva hasta el éxito para que reintentar no duplique la orden. */
    private UUID pendiente = UUID.randomUUID();

    @FXML
    private VBox contenido;
    @FXML
    private Label etiquetaCuenta;
    @FXML
    private TextField cuenta;
    @FXML
    private Label etiquetaMonto;
    @FXML
    private TextField monto;
    @FXML
    private Label etiquetaDescripcion;
    @FXML
    private TextField descripcion;
    @FXML
    private Label nombreRespaldo;
    @FXML
    private Label ayuda;
    @FXML
    private Button registrar;
    @FXML
    private Label mensaje;
    @FXML
    private Label mensajeLista;
    @FXML
    private ListView<UUID> ordenes;
    @FXML
    private Label detalle;

    public ControladorOperador(Navegador navegador) {
        this.navegador = navegador;
    }

    @FXML
    private void initialize() {
        etiquetaCuenta.setLabelFor(cuenta);
        etiquetaMonto.setLabelFor(monto);
        etiquetaDescripcion.setLabelFor(descripcion);
        for (TextField campo : new TextField[] {cuenta, monto, descripcion}) {
            campo.textProperty().addListener((origen, anterior, nuevo) -> cambio());
        }
        navegador.firma().addListener((origen, anterior, llave) -> revisar());
        ordenes.getSelectionModel().selectedItemProperty().addListener((origen, anterior, id) -> consultar(id));
        revisar();
        actualizar();
    }

    @FXML
    private void actualizar() {
        detalle.setText("");
        navegador.ejecutar(contenido, mensajeLista, "Consultando órdenes",
                () -> navegador.ordenes().listar(navegador.sesion()), ids -> {
                    ordenes.getItems().setAll(ids);
                    mensajeLista.setText(ids.isEmpty() ? "Aún no tienes órdenes." : "");
                });
    }

    @FXML
    private void elegirRespaldo() {
        File elegido = navegador.elegirArchivo("Elige el documento de respaldo");
        if (elegido == null) {
            return;
        }
        try {
            respaldo = RespaldoDocumento.desde(elegido.toPath());
            nombreRespaldo.setText(elegido.getName());
            Navegador.informar(mensaje, "", false);
        } catch (IOException ilegible) {
            Navegador.informar(mensaje, "No se pudo leer el documento. Elige otro.", true);
        } catch (IllegalArgumentException fueraDeTamano) {
            Navegador.informar(mensaje, fueraDeTamano.getMessage(), true);
        }
        cambio();
    }

    @FXML
    private void registrar() {
        UUID id = pendiente;
        CuentaBeneficiario destino = new CuentaBeneficiario(cuenta.getText());
        MontoOrden importe = new MontoOrden(new BigDecimal(monto.getText()));
        DescripcionOrden concepto = new DescripcionOrden(descripcion.getText());
        RespaldoDocumento documento = respaldo;
        navegador.ejecutar(contenido, mensaje, "Firmando y registrando", () -> {
            navegador.ordenes().registrar(navegador.sesion(), id, destino, importe, concepto, documento,
                    navegador.firma().get());
            return null;
        }, nada -> {
            cuenta.clear();
            monto.clear();
            descripcion.clear();
            respaldo = null;
            nombreRespaldo.setText("Sin documento");
            cambio();
            Navegador.informar(mensaje, "Orden registrada.", false);
            actualizar();
        });
    }

    static String resumen(ServicioOrdenes.Orden orden) {
        return "Cuenta: " + orden.cuenta
                + "\nMonto: $" + orden.monto.toPlainString()
                + "\nDescripción: " + orden.descripcion
                + "\nSolicitante: usuario " + orden.solicitanteId
                + "\nHuella del respaldo: " + orden.huella
                + "\nEstado: " + orden.estado;
    }

    private void consultar(UUID id) {
        detalle.setText("");
        if (id != null) {
            navegador.ejecutar(contenido, mensajeLista, "Consultando la orden",
                    () -> navegador.ordenes().consultar(navegador.sesion(), id),
                    orden -> detalle.setText(resumen(orden)));
        }
    }

    private void cambio() {
        pendiente = UUID.randomUUID();
        revisar();
    }

    private void revisar() {
        String falta = falta();
        ayuda.setText(falta);
        registrar.setDisable(!falta.isEmpty());
    }

    private String falta() {
        if (navegador.firma().get() == null) {
            return "Carga tu llave de firma.";
        }
        if (!cuenta.getText().matches("[0-9]{18}")) {
            return "La cuenta debe tener 18 dígitos.";
        }
        try {
            new MontoOrden(new BigDecimal(monto.getText()));
        } catch (IllegalArgumentException invalido) {
            return "Escribe un monto mayor que 0 con hasta dos decimales.";
        }
        try {
            new DescripcionOrden(descripcion.getText());
        } catch (IllegalArgumentException invalida) {
            return "La descripción necesita de 5 a 250 caracteres.";
        }
        return respaldo == null ? "Elige el documento de respaldo." : "";
    }
}

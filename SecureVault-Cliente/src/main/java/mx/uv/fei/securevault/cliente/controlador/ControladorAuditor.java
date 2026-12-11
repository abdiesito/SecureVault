package mx.uv.fei.securevault.cliente.controlador;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;

/** Consulta y verificación de la bitácora. RF-05, CU-05. */
public final class ControladorAuditor {

    private final Navegador navegador;

    @FXML
    private VBox contenido;
    @FXML
    private Label resultado;
    @FXML
    private Label mensaje;
    @FXML
    private ListView<String> eventos;

    public ControladorAuditor(Navegador navegador) {
        this.navegador = navegador;
    }

    @FXML
    private void consultar() {
        navegador.ejecutar(contenido, mensaje, "Consultando la bitácora",
                () -> navegador.auditoria().consultar(navegador.sesion()), lista -> eventos.getItems().setAll(lista));
    }

    @FXML
    private void verificar() {
        resultado.setText("");
        navegador.ejecutar(contenido, mensaje, "Verificando la cadena",
                () -> navegador.auditoria().verificar(navegador.sesion()), ruptura -> Navegador.informar(resultado,
                        ruptura.isPresent()
                                ? "Cadena rota: el primer registro alterado es el #" + ruptura.getAsLong() + "."
                                : "Cadena íntegra.",
                        ruptura.isPresent()));
    }
}

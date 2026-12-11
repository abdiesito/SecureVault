package mx.uv.fei.securevault.cliente.controlador;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import mx.uv.fei.securevault.cliente.modelo.SesionUsuario;

/** Identidad visible y cierre de sesión en todas las pantallas. RF-07, CU-06. */
public final class ControladorEncabezado {

    private final Navegador navegador;

    @FXML
    private Label identidad;

    public ControladorEncabezado(Navegador navegador) {
        this.navegador = navegador;
    }

    @FXML
    private void initialize() {
        SesionUsuario sesion = navegador.sesion();
        String rol;
        switch (sesion.getRol()) {
            case OPERADOR:
                rol = "Operador";
                break;
            case AUTORIZADOR:
                rol = "Supervisor";
                break;
            default:
                rol = "Auditor";
        }
        identidad.setText(rol + " · usuario " + sesion.getId().getValor());
    }

    @FXML
    private void salir() {
        navegador.salir();
    }
}

package mx.uv.fei.securevault.cliente.controlador;

import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.security.PrivateKey;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import mx.uv.fei.securevault.cliente.modelo.CanalProxy;
import mx.uv.fei.securevault.cliente.modelo.ServicioAuditoria;
import mx.uv.fei.securevault.cliente.modelo.ServicioOrdenes;
import mx.uv.fei.securevault.cliente.modelo.ServicioSesion;
import mx.uv.fei.securevault.cliente.modelo.SesionUsuario;

/** Cambia de pantalla según la sesión y ejecuta las operaciones fuera del hilo de la interfaz. D-005c. */
public final class Navegador {

    private final ServicioSesion sesiones;
    private final ServicioOrdenes ordenes;
    private final ServicioAuditoria auditoria;
    private final Executor trabajo;
    private final Executor interfaz;
    private final Consumer<Parent> mostrar;
    private final Predicate<String> confirmar;
    private final Function<String, File> elegirArchivo;
    private SesionUsuario sesion;
    private ObjectProperty<PrivateKey> firma = new SimpleObjectProperty<>();

    public Navegador(ServicioSesion sesiones, ServicioOrdenes ordenes, ServicioAuditoria auditoria,
            Executor trabajo, Executor interfaz, Consumer<Parent> mostrar, Predicate<String> confirmar,
            Function<String, File> elegirArchivo) {
        this.sesiones = sesiones;
        this.ordenes = ordenes;
        this.auditoria = auditoria;
        this.trabajo = trabajo;
        this.interfaz = interfaz;
        this.mostrar = mostrar;
        this.confirmar = confirmar;
        this.elegirArchivo = elegirArchivo;
    }

    public Label mostrarLogin(String aviso) {
        olvidarSesion();
        FXMLLoader cargador = cargar("login");
        Label mensaje = (Label) cargador.getNamespace().get("mensaje");
        mensaje.setText(aviso);
        mostrar.accept(cargador.getRoot());
        return mensaje;
    }

    public void abrir(SesionUsuario nueva) {
        olvidarSesion();
        sesion = nueva;
        switch (nueva.getRol()) {
            case OPERADOR:
                mostrar.accept(cargar("operador").getRoot());
                break;
            case AUTORIZADOR:
                mostrar.accept(cargar("supervisor").getRoot());
                break;
            default:
                mostrar.accept(cargar("auditor").getRoot());
        }
    }

    /** Revoca el token y olvida la llave de firma, aunque el servidor no responda. */
    void salir() {
        SesionUsuario saliente = sesion;
        Label mensaje = mostrarLogin("Cerrando sesión…");
        trabajo.execute(() -> {
            String aviso = "Sesión cerrada.";
            try {
                sesiones.cerrar(saliente);
            } catch (Exception sinConfirmacion) {
                aviso = "Saliste, pero el servidor no confirmó el cierre.";
            }
            String resultado = aviso;
            interfaz.execute(() -> mensaje.setText(resultado));
        });
    }

    <T> void ejecutar(Node bloqueo, Label mensaje, String enCurso, Callable<T> tarea, Consumer<T> alTerminar) {
        SesionUsuario alEmpezar = sesion;
        Node foco = bloqueo.getScene() == null ? null : bloqueo.getScene().getFocusOwner();
        informar(mensaje, enCurso + "…", false);
        bloqueo.setDisable(true);
        trabajo.execute(() -> {
            try {
                T resultado = tarea.call();
                interfaz.execute(() -> {
                    if (sesion == alEmpezar) {
                        reanudar(bloqueo, foco);
                        informar(mensaje, "", false);
                        alTerminar.accept(resultado);
                    }
                });
            } catch (Exception fallo) {
                interfaz.execute(() -> {
                    if (sesion != alEmpezar) {
                        return;
                    }
                    reanudar(bloqueo, foco);
                    informar(mensaje, explicar(fallo), true);
                    if (alEmpezar != null && fallo instanceof CanalProxy.Rechazo
                            && ((CanalProxy.Rechazo) fallo).codigo() == 401) {
                        mostrarLogin(explicar(fallo));
                    }
                });
            }
        });
    }

    static void informar(Label mensaje, String texto, boolean error) {
        mensaje.setText(texto);
        mensaje.getStyleClass().remove("error");
        if (error) {
            mensaje.getStyleClass().add("error");
        }
    }

    SesionUsuario sesion() {
        return sesion;
    }

    ObjectProperty<PrivateKey> firma() {
        return firma;
    }

    ServicioSesion sesiones() {
        return sesiones;
    }

    ServicioOrdenes ordenes() {
        return ordenes;
    }

    ServicioAuditoria auditoria() {
        return auditoria;
    }

    boolean confirmar(String pregunta) {
        return confirmar.test(pregunta);
    }

    File elegirArchivo(String titulo) {
        return elegirArchivo.apply(titulo);
    }

    private void olvidarSesion() {
        sesion = null;
        firma = new SimpleObjectProperty<>();
    }

    private static void reanudar(Node bloqueo, Node foco) {
        bloqueo.setDisable(false);
        if (foco != null) {
            foco.requestFocus();
        }
    }

    private static String explicar(Exception fallo) {
        if (fallo instanceof SocketException || fallo instanceof SocketTimeoutException
                || fallo instanceof EOFException) {
            return "No hay conexión con el Proxy. Verifica que esté encendido e intenta de nuevo.";
        }
        if ((fallo instanceof IOException || fallo instanceof IllegalArgumentException)
                && fallo.getMessage() != null) {
            return fallo.getMessage();
        }
        return "No se pudo completar la operación de forma segura.";
    }

    private FXMLLoader cargar(String pantalla) {
        FXMLLoader cargador = new FXMLLoader(Navegador.class.getResource(
                "/mx/uv/fei/securevault/cliente/vista/" + pantalla + ".fxml"));
        cargador.setControllerFactory(tipo -> {
            try {
                return tipo.getConstructor(Navegador.class).newInstance(this);
            } catch (ReflectiveOperationException imposible) {
                throw new IllegalStateException("Controlador sin constructor esperado", imposible);
            }
        });
        try {
            cargador.load();
            return cargador;
        } catch (IOException dañada) {
            throw new IllegalStateException("No se pudo cargar la pantalla " + pantalla, dañada);
        }
    }
}

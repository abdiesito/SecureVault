package mx.uv.fei.securevault.cliente;

import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;
import mx.uv.fei.securevault.cliente.controlador.Navegador;
import mx.uv.fei.securevault.cliente.modelo.CanalProxy;
import mx.uv.fei.securevault.cliente.modelo.GestorLlaves;
import mx.uv.fei.securevault.cliente.modelo.ServicioAuditoria;
import mx.uv.fei.securevault.cliente.modelo.ServicioOrdenes;
import mx.uv.fei.securevault.cliente.modelo.ServicioSesion;
import mx.uv.fei.securevault.cliente.modelo.SobreCore;

/** Arma el modelo, las vistas y los controladores del Cliente. D-005c. */
public class MainCliente extends Application {
    @Override
    public void start(Stage primaryStage) {
        Scene escena = new Scene(new StackPane(), 960, 720);
        primaryStage.setTitle("SecureVault - Cliente");
        primaryStage.setScene(escena);
        arrancar(System.getenv(), escena::setRoot, primaryStage);
        primaryStage.show();
    }

    static void arrancar(Map<String, String> entorno, Consumer<Parent> mostrar, Window ventana) {
        try {
            GestorLlaves llaves = GestorLlaves.desdeEntorno(entorno);
            CanalProxy.Canal canal = CanalProxy.desdeEntorno(entorno, llaves.proxy())::enviar;
            SobreCore sobres = new SobreCore(llaves.login());
            Executor trabajo = Executors.newSingleThreadExecutor(tarea -> {
                Thread hilo = new Thread(tarea, "securevault-red");
                hilo.setDaemon(true);
                return hilo;
            });
            new Navegador(new ServicioSesion(canal, sobres), new ServicioOrdenes(canal, sobres),
                    new ServicioAuditoria(canal), trabajo, Platform::runLater, mostrar,
                    pregunta -> confirmar(ventana, pregunta), titulo -> {
                        FileChooser selector = new FileChooser();
                        selector.setTitle(titulo);
                        return selector.showOpenDialog(ventana);
                    }).mostrarLogin("");
        } catch (IllegalArgumentException configuracion) {
            Label mensaje = new Label(configuracion.getMessage());
            mensaje.setId("mensaje");
            mensaje.setWrapText(true);
            mostrar.accept(new VBox(mensaje));
        }
    }

    private static boolean confirmar(Window ventana, String pregunta) {
        ButtonType si = new ButtonType("Confirmar", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert dialogo = new Alert(Alert.AlertType.CONFIRMATION, pregunta, si, no);
        dialogo.initOwner(ventana);
        dialogo.setHeaderText(null);
        return dialogo.showAndWait().orElse(no) == si;
    }

    public static void main(String[] args) {
        launch(args);
    }
}

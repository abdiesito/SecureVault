package mx.uv.fei.securevault.cliente;

import mx.uv.fei.securevault.cliente.controlador.Navegador;
import mx.uv.fei.securevault.cliente.modelo.servicio.AuditoriaService;
import mx.uv.fei.securevault.cliente.modelo.servicio.AutenticacionService;
import mx.uv.fei.securevault.cliente.modelo.servicio.ComunicacionProxyService;
import mx.uv.fei.securevault.cliente.modelo.servicio.OrdenService;
import mx.uv.fei.securevault.cliente.utilidades.CifradoCoreUtil;
import mx.uv.fei.securevault.cliente.utilidades.GestorLlaves;
import mx.uv.fei.securevault.cliente.utilidades.Utilidades;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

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
            ComunicacionProxyService.Canal canal = ComunicacionProxyService.desdeEntorno(entorno, llaves.proxy())::enviar;
            CifradoCoreUtil sobres = new CifradoCoreUtil(llaves.login());
            Executor trabajo = Executors.newSingleThreadExecutor(tarea -> {
                Thread hilo = new Thread(tarea, "securevault-red");
                hilo.setDaemon(true);
                return hilo;
            });
            new Navegador(new AutenticacionService(canal, sobres), new OrdenService(canal, sobres),
                    new AuditoriaService(canal), trabajo, Platform::runLater, mostrar,
                    pregunta -> Utilidades.mostrarConfirmacion(ventana, pregunta), titulo -> {
                        FileChooser selector = new FileChooser();
                        selector.setTitle(titulo);
                        return selector.showOpenDialog(ventana);
                    }).mostrarLogin("");
        } catch (IllegalArgumentException configuracion) {
            Label mensaje = new Label(configuracion.getMessage());
            mensaje.setId("lblMensaje");
            mensaje.setWrapText(true);
            mostrar.accept(new VBox(mensaje));
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}

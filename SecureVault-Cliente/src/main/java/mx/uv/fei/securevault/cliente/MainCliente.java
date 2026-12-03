package mx.uv.fei.securevault.cliente;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class MainCliente extends Application {
    @Override
    public void start(Stage primaryStage) {
        primaryStage.setTitle("SecureVault - Cliente");
        primaryStage.setScene(new Scene(new StackPane(new Label("SecureVault JavaFX 8 OK")), 400, 250));
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

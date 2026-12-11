package mx.uv.fei.securevault.cliente;

import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;

/** Utilidades para ejecutar pruebas en el hilo de JavaFX. */
public final class FxDePrueba {

    private FxDePrueba() {
    }

    public static <T> T enFx(Callable<T> accion) throws Exception {
        new JFXPanel();
        FutureTask<T> tarea = new FutureTask<>(accion);
        Platform.runLater(tarea);
        return tarea.get(30, TimeUnit.SECONDS);
    }

    public static void montar(Parent raiz) {
        if (raiz.getScene() == null) {
            new Scene(raiz, 900, 700);
        }
        raiz.applyCss();
        raiz.layout();
    }

    @SuppressWarnings("unchecked")
    public static <T extends Node> T buscar(Parent raiz, String id) {
        montar(raiz);
        Node nodo = raiz.lookup("#" + id);
        if (nodo == null) {
            throw new AssertionError("No existe #" + id);
        }
        return (T) nodo;
    }

    public static String texto(Parent raiz, String id) {
        return FxDePrueba.<Labeled>buscar(raiz, id).getText();
    }

    public static void pulsar(Parent teclado, String teclas) {
        montar(teclado.getScene() == null ? teclado : (Parent) teclado.getScene().getRoot());
        for (char tecla : teclas.toCharArray()) {
            boton(teclado, String.valueOf(tecla)).fire();
        }
    }

    public static Button boton(Parent raiz, String texto) {
        Button hallado = hallar(raiz, texto);
        if (hallado == null) {
            throw new AssertionError("No existe el botón " + texto);
        }
        return hallado;
    }

    private static Button hallar(Parent raiz, String texto) {
        for (Node hijo : raiz.getChildrenUnmodifiable()) {
            if (hijo instanceof Button && texto.equals(((Button) hijo).getText())) {
                return (Button) hijo;
            }
            if (hijo instanceof Parent) {
                Button hallado = hallar((Parent) hijo, texto);
                if (hallado != null) {
                    return hallado;
                }
            }
        }
        return null;
    }
}

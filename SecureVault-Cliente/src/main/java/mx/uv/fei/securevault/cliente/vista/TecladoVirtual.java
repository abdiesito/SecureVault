package mx.uv.fei.securevault.cliente.vista;

import mx.uv.fei.securevault.cliente.utilidades.CapturaSecreta;
import mx.uv.fei.securevault.cliente.utilidades.TecladoMfa;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;

/**
 * Teclas virtuales para PIN (seis dígitos) o contraseña. Cada tecla es un botón, así que también se usa
 * con Tab y Espacio. RF-01, RNF-06, D-005c.
 */
public final class TecladoVirtual extends VBox {

    private static final String DIGITOS = "1234567890";
    private static final String MINUSCULAS = "abcdefghijklmnopqrstuvwxyz";
    private static final String MAYUSCULAS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String SIMBOLOS = "1234567890!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~";

    private final TecladoMfa pin = new TecladoMfa();
    private final CapturaSecreta texto = new CapturaSecreta();
    private final ReadOnlyIntegerWrapper cantidad = new ReadOnlyIntegerWrapper();
    private final Label estado = new Label();
    private final TilePane teclas = new TilePane(4, 4);
    private final HBox acciones = new HBox(4);
    private String etiqueta = "PIN";
    private boolean completo;

    public TecladoVirtual() {
        super(6);
        getStyleClass().add("teclado");
        // Sin este tope la rejilla se estira y pierde sus columnas.
        teclas.setMaxWidth(Region.USE_PREF_SIZE);
        getChildren().addAll(estado, teclas, acciones);
        construir();
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public void setEtiqueta(String etiqueta) {
        this.etiqueta = etiqueta;
        actualizar();
    }

    public boolean isCompleto() {
        return completo;
    }

    public void setCompleto(boolean completo) {
        this.completo = completo;
        construir();
    }

    public ReadOnlyIntegerProperty cantidadProperty() {
        return cantidad.getReadOnlyProperty();
    }

    /** Texto visible del avance, que nunca revela lo capturado. */
    public String estado() {
        return estado.getText();
    }

    public char[] tomar() {
        char[] secreto = texto.tomar();
        actualizar();
        return secreto;
    }

    public PinMfa tomarPin() {
        PinMfa capturado = pin.tomarPin();
        actualizar();
        return capturado;
    }

    private void construir() {
        acciones.getChildren().clear();
        if (completo) {
            teclas.setPrefColumns(10);
            mostrar(MINUSCULAS);
            acciones.getChildren().addAll(
                    boton("abc", e -> mostrar(MINUSCULAS)),
                    boton("ABC", e -> mostrar(MAYUSCULAS)),
                    boton("123 #", e -> mostrar(SIMBOLOS)),
                    boton("Espacio", e -> pulsar(' ')));
        } else {
            teclas.setPrefColumns(3);
            mostrar(DIGITOS);
        }
        acciones.getChildren().addAll(
                boton("Borrar", e -> {
                    if (completo) {
                        texto.borrar();
                    } else {
                        pin.borrar();
                    }
                    actualizar();
                }),
                boton("Limpiar", e -> {
                    texto.limpiar();
                    pin.limpiar();
                    actualizar();
                }));
        actualizar();
    }

    private void mostrar(String juego) {
        teclas.getChildren().clear();
        for (char tecla : juego.toCharArray()) {
            teclas.getChildren().add(boton(String.valueOf(tecla), e -> pulsar(tecla)));
        }
    }

    private void pulsar(char tecla) {
        if (completo) {
            texto.pulsar(tecla);
        } else {
            pin.pulsar(tecla);
        }
        actualizar();
    }

    private void actualizar() {
        cantidad.set(completo ? texto.cantidad() : pin.cantidad());
        estado.setText(etiqueta + ": " + cantidad.get() + (completo ? " caracteres" : " de 6 dígitos"));
    }

    private static Button boton(String rotulo, EventHandler<ActionEvent> accion) {
        Button boton = new Button(rotulo);
        boton.setMnemonicParsing(false);
        boton.setOnAction(accion);
        return boton;
    }
}

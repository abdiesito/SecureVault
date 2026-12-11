package mx.uv.fei.securevault.cliente.vista;

import static mx.uv.fei.securevault.cliente.FxDePrueba.boton;
import static mx.uv.fei.securevault.cliente.FxDePrueba.enFx;
import static mx.uv.fei.securevault.cliente.FxDePrueba.pulsar;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import javafx.scene.control.Button;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import org.junit.Test;

/** RF-01, RNF-06, CU-01. D-005c. */
public class TecladoVirtualTest {

    @Test
    public void elPinSeCapturaConTeclasEnfocables() throws Exception {
        enFx(() -> {
            TecladoVirtual teclado = new TecladoVirtual();
            teclado.setEtiqueta("PIN");
            pulsar(teclado, "12345");
            assertEquals("PIN: 5 de 6 dígitos", teclado.estado());
            boton(teclado, "Borrar").fire();
            pulsar(teclado, "56");

            assertEquals(6, teclado.cantidadProperty().get());
            assertTrue(boton(teclado, "7").isFocusTraversable());
            try (PinMfa pin = teclado.tomarPin()) {
                assertArrayEquals("123456".toCharArray(), pin.consumir());
            }
            assertEquals(0, teclado.cantidadProperty().get());
            return null;
        });
    }

    @Test
    public void elTecladoCompletoCambiaDeJuegoYNoPierdeSimbolos() throws Exception {
        enFx(() -> {
            TecladoVirtual teclado = new TecladoVirtual();
            teclado.setCompleto(true);
            pulsar(teclado, "a");
            boton(teclado, "ABC").fire();
            pulsar(teclado, "B");
            boton(teclado, "123 #").fire();
            pulsar(teclado, "1_");
            boton(teclado, "Espacio").fire();

            assertTrue(teclado.isCompleto());
            assertArrayEquals("aB1_ ".toCharArray(), teclado.tomar());
            return null;
        });
    }

    @Test
    public void elPinConservaTresColumnasAunqueSobreEspacio() throws Exception {
        enFx(() -> {
            TecladoVirtual teclado = new TecladoVirtual();
            new javafx.scene.Scene(teclado, 900, 400);
            teclado.applyCss();
            teclado.layout();

            assertTrue(boton(teclado, "4").getLayoutY() > boton(teclado, "1").getLayoutY());
            return null;
        });
    }

    @Test
    public void limpiarVaciaLaCaptura() throws Exception {
        enFx(() -> {
            TecladoVirtual teclado = new TecladoVirtual();
            pulsar(teclado, "99");
            Button limpiar = boton(teclado, "Limpiar");
            limpiar.fire();

            assertEquals(0, teclado.cantidadProperty().get());
            return null;
        });
    }
}

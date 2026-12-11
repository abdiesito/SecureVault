package mx.uv.fei.securevault.cliente.controlador;

import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import static mx.uv.fei.securevault.cliente.FxDePrueba.buscar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.enFx;
import static mx.uv.fei.securevault.cliente.FxDePrueba.texto;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.ConnectException;

import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import org.junit.Test;

/** RF-01, RF-07, CU-01, CU-06. D-005c. */
public class NavegadorTest {

    @Test
    public void cadaRolAbreSuPantalla() throws Exception {
        enFx(() -> {
            String[][] casos = {{"OPERADOR", "btnRegistrar"}, {"AUTORIZADOR", "btnAutorizar"}, {"AUDITOR", "btnVerificar"}};
            for (String[] caso : casos) {
                EscenarioDePrueba escenario = new EscenarioDePrueba();
                escenario.entrar(caso[0]);
                assertNotNull(buscar(escenario.raiz, caso[1]));
            }
            return null;
        });
    }

    @Test
    public void informaElFalloDeConexionEnTexto() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            Label mensaje = new Label();
            VBox bloqueo = new VBox();

            escenario.navegador.ejecutar(bloqueo, mensaje, "Enviando", () -> {
                throw new ConnectException("refused");
            }, nada -> { });

            assertTrue(mensaje.getText().contains("No hay conexión con el Proxy"));
            assertFalse(bloqueo.isDisable());
            return null;
        });
    }

    @Test
    public void unaSesionVencidaRegresaAlInicio() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.entrar("AUDITOR");
            escenario.respuestas.put(AccionProtocolo.CONSULTAR_BITACORA,
                    EscenarioDePrueba.fallo(401));

            escenario.navegador.ejecutar(new VBox(), new Label(), "Consultando",
                    () -> escenario.navegador.auditoria().consultar(escenario.navegador.sesion()), nada -> { });

            assertNull(escenario.navegador.sesion());
            assertTrue(texto(escenario.raiz, "lblMensaje").contains("Tu sesión terminó"));
            assertEquals(1, escenario.enviadas.size());
            return null;
        });
    }
}

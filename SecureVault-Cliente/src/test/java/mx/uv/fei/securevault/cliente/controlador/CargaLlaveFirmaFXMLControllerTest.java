package mx.uv.fei.securevault.cliente.controlador;

import static mx.uv.fei.securevault.cliente.FxDePrueba.buscar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.enFx;
import static mx.uv.fei.securevault.cliente.FxDePrueba.pulsar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.texto;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import mx.uv.fei.securevault.cliente.FxDePrueba;
import java.io.File;

import javafx.scene.control.Button;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** RF-01, RNF-06. D-006c. */
public class CargaLlaveFirmaFXMLControllerTest {

    @Rule
    public final TemporaryFolder carpeta = new TemporaryFolder();

    private File almacen() throws Exception {
        File archivo = new File(carpeta.getRoot(), "firma.p12");
        Process keytool = new ProcessBuilder(System.getProperty("java.home") + "/bin/keytool", "-genkeypair",
                "-storetype", "PKCS12", "-keyalg", "RSA", "-keysize", "2048", "-alias", "firma",
                "-dname", "CN=prueba", "-validity", "1", "-keystore", archivo.getPath(),
                "-storepass", "sintetica", "-keypass", "sintetica").inheritIO().start();
        assertEquals(0, keytool.waitFor());
        return archivo;
    }

    private static void cargar(EscenarioDePrueba escenario, String contrasena) {
        FxDePrueba.<Button>buscar(escenario.raiz, "btnElegirLlave").fire();
        pulsar(buscar(escenario.raiz, "tvClaveLlave"), contrasena);
        FxDePrueba.<Button>buscar(escenario.raiz, "btnCargarLlave").fire();
    }

    @Test
    public void cargaLaLlaveElegida() throws Exception {
        File archivo = almacen();
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.entrar("OPERADOR");
            escenario.archivo = archivo;
            assertTrue(FxDePrueba.<Button>buscar(escenario.raiz, "btnCargarLlave").isDisable());

            cargar(escenario, "sintetica");

            assertNotNull(escenario.navegador.firma().get());
            assertEquals("Llave de firma cargada.", texto(escenario.raiz, "lblEstadoLlave"));
            return null;
        });
    }

    @Test
    public void explicaUnaContrasenaIncorrecta() throws Exception {
        File archivo = almacen();
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.entrar("OPERADOR");
            escenario.archivo = archivo;

            cargar(escenario, "equivocada");

            assertNull(escenario.navegador.firma().get());
            assertTrue(texto(escenario.raiz, "lblMensajeLlave").contains("Revisa la contraseña"));
            return null;
        });
    }
}

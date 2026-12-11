package mx.uv.fei.securevault.cliente.controlador;

import mx.uv.fei.securevault.cliente.FxDePrueba;
import static mx.uv.fei.securevault.cliente.FxDePrueba.buscar;
import static mx.uv.fei.securevault.cliente.FxDePrueba.enFx;
import static mx.uv.fei.securevault.cliente.FxDePrueba.texto;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.UUID;

import javafx.scene.control.Button;
import javafx.scene.control.ListView;
import javafx.scene.control.TextInputControl;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** RF-02, RNF-07, CU-02. */
public class ControladorOperadorTest {

    private static final String ID = "11111111-2222-3333-4444-555555555555";

    @Rule
    public final TemporaryFolder carpeta = new TemporaryFolder();

    private static void escribir(EscenarioDePrueba escenario, String id, String valor) {
        FxDePrueba.<TextInputControl>buscar(escenario.raiz, id).setText(valor);
    }

    @Test
    public void registraUnaOrdenValidaYLimpiaElFormulario() throws Exception {
        File respaldo = carpeta.newFile("respaldo.pdf");
        Files.write(respaldo.toPath(), new byte[] {1, 2, 3});
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.respuestas.put(AccionProtocolo.LISTAR_ORDENES, EscenarioDePrueba.ok("[]"));
            escenario.entrar("OPERADOR");
            escenario.archivo = respaldo;
            Button registrar = buscar(escenario.raiz, "registrar");
            assertEquals("Carga tu llave de firma.", texto(escenario.raiz, "ayuda"));
            escenario.navegador.firma().set(escenario.llaves.getPrivate());
            assertEquals("La cuenta debe tener 18 dígitos.", texto(escenario.raiz, "ayuda"));
            escribir(escenario, "cuenta", "012345678901234567");
            assertEquals("Escribe un monto mayor que 0 con hasta dos decimales.", texto(escenario.raiz, "ayuda"));
            escribir(escenario, "monto", "1500.50");
            assertEquals("La descripción necesita de 5 a 250 caracteres.", texto(escenario.raiz, "ayuda"));
            escribir(escenario, "descripcion", "Pago de prueba");
            assertEquals("Elige el documento de respaldo.", texto(escenario.raiz, "ayuda"));
            assertTrue(registrar.isDisable());
            FxDePrueba.<Button>buscar(escenario.raiz, "elegirRespaldo").fire();
            assertFalse(registrar.isDisable());

            registrar.fire();

            assertEquals(AccionProtocolo.REGISTRAR_ORDEN, escenario.enviadas.get(1).getAccion());
            assertEquals("Orden registrada.", texto(escenario.raiz, "mensaje"));
            assertEquals("", FxDePrueba.<TextInputControl>buscar(escenario.raiz, "cuenta").getText());
            return null;
        });
    }

    @Test
    public void muestraElDetalleDeLaOrdenElegida() throws Exception {
        enFx(() -> {
            EscenarioDePrueba escenario = new EscenarioDePrueba();
            escenario.respuestas.put(AccionProtocolo.LISTAR_ORDENES,
                    EscenarioDePrueba.ok("[\"" + ID + "\"]"));
            escenario.entrar("OPERADOR");
            ListView<UUID> ordenes = buscar(escenario.raiz, "ordenes");
            assertEquals(1, ordenes.getItems().size());
            escenario.respuestas.put(AccionProtocolo.LISTAR_ORDENES, EscenarioDePrueba.ok("{\"id\":\"" + ID
                    + "\",\"solicitanteId\":5,\"cuentaBeneficiario\":\"012345678901234567\",\"monto\":10.00,"
                    + "\"descripcion\":\"Pago de prueba\",\"hashDocumento\":\""
                    + String.join("", java.util.Collections.nCopies(64, "a"))
                    + "\",\"firma\":\"AQID\",\"estado\":\"PENDIENTE\"}"));

            ordenes.getSelectionModel().select(0);

            assertTrue(texto(escenario.raiz, "detalle").contains("Estado: PENDIENTE"));
            return null;
        });
    }
}

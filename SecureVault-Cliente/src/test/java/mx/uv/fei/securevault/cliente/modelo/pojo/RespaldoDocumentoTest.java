package mx.uv.fei.securevault.cliente.modelo.pojo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import mx.uv.fei.securevault.cliente.ModeloFixtures;
import mx.uv.fei.securevault.cliente.ProxyDePrueba;
import mx.uv.fei.securevault.cliente.modelo.servicio.ComunicacionProxyService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.Collections;
import java.util.UUID;

import com.google.gson.JsonObject;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** RF-02, RNF-05, RNF-07, CU-02. */
public class RespaldoDocumentoTest {

    @Rule
    public final TemporaryFolder carpeta = new TemporaryFolder();

    @Test
    public void calculaLaHuella() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                RespaldoDocumento.de("abc".getBytes(StandardCharsets.US_ASCII)).huella().getValor());
    }

    @Test
    public void rechazaVacioOExcesoTambienDesdeArchivo() throws Exception {
        Path grande = carpeta.newFile("grande.bin").toPath();
        Files.write(grande, new byte[RespaldoDocumento.MAX_BYTES + 1]);

        assertThrows(IllegalArgumentException.class, () -> RespaldoDocumento.de(new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> RespaldoDocumento.desde(grande));
    }

    @Test
    public void elMaximoCabeEnLaTramaEnElPeorCaso() throws Exception {
        KeyPair llaves = ModeloFixtures.llaves();
        JsonObject orden = new JsonObject();
        orden.addProperty("id", UUID.randomUUID().toString());
        orden.addProperty("cuentaBeneficiario", "000000000000000000");
        orden.addProperty("monto", 10_000_000.00);
        orden.addProperty("descripcion", String.join("", Collections.nCopies(250, "<")));
        orden.addProperty("hashDocumento", String.join("", Collections.nCopies(64, "a")));
        orden.addProperty("firma", ModeloFixtures.base64(new byte[256]));
        orden.addProperty("respaldo", RespaldoDocumento.de(new byte[RespaldoDocumento.MAX_BYTES]).base64());

        try (ProxyDePrueba proxy = new ProxyDePrueba(llaves, ModeloFixtures.ok(null), true)) {
            new ComunicacionProxyService("127.0.0.1", proxy.puerto(), llaves.getPublic()).enviar(new PeticionInterna(
                    AccionProtocolo.REGISTRAR_ORDEN, String.join("", Collections.nCopies(512, "t")),
                    orden.toString()));

            assertTrue(proxy.bytesRecibidos <= 65536);
        }
    }
}

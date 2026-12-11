package mx.uv.fei.securevault.cliente.utilidades;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import mx.uv.fei.securevault.cliente.ModeloFixtures;
import java.io.IOException;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** RF-01, RNF-01, RNF-06, CU-01. D-006c. */
public class GestorLlavesTest {

    @Rule
    public final TemporaryFolder carpeta = new TemporaryFolder();

    @Test
    public void cargaLasPublicasFijadas() throws Exception {
        KeyPair proxy = ModeloFixtures.llaves();
        KeyPair login = ModeloFixtures.llaves();

        GestorLlaves llaves = GestorLlaves.desdeEntorno(ModeloFixtures.entorno(proxy, login));

        assertArrayEquals(proxy.getPublic().getEncoded(), llaves.proxy().getEncoded());
        assertArrayEquals(login.getPublic().getEncoded(), llaves.login().getEncoded());
    }

    @Test
    public void nombraLaVariableQueFaltaOEsInvalida() throws Exception {
        KeyPair llaves = ModeloFixtures.llaves();
        for (String valor : new String[] {null, "no es base64", "AAAA"}) {
            Map<String, String> entorno = ModeloFixtures.entorno(llaves, llaves);
            entorno.put("SECUREVAULT_CLIENT_CORE_LOGIN_PUBLIC_KEY", valor);

            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> GestorLlaves.desdeEntorno(entorno));
            assertTrue(error.getMessage().contains("SECUREVAULT_CLIENT_CORE_LOGIN_PUBLIC_KEY"));
        }
    }

    @Test
    public void abreLaPrivadaDeUnPkcs12YBorraLaContrasena() throws Exception {
        Path archivo = carpeta.getRoot().toPath().resolve("firma.p12");
        Process keytool = new ProcessBuilder(System.getProperty("java.home") + "/bin/keytool", "-genkeypair",
                "-storetype", "PKCS12", "-keyalg", "RSA", "-keysize", "2048", "-alias", "firma",
                "-dname", "CN=prueba", "-validity", "1", "-keystore", archivo.toString(),
                "-storepass", "sintetica1", "-keypass", "sintetica1").inheritIO().start();
        assertEquals(0, keytool.waitFor());
        char[] clave = "sintetica1".toCharArray();

        PrivateKey privada = GestorLlaves.cargarFirma(archivo, clave);

        assertEquals("RSA", privada.getAlgorithm());
        assertArrayEquals(new char[10], clave);
        assertThrows(IOException.class, () -> GestorLlaves.cargarFirma(archivo, "otra".toCharArray()));
    }
}

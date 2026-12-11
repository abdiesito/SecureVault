package mx.uv.fei.securevault.core.demo;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import mx.uv.fei.securevault.core.persistencia.BitacoraRepositorio;
import mx.uv.fei.securevault.core.persistencia.CifradorRepositorios;
import mx.uv.fei.securevault.core.persistencia.TokenRevocadoRepositorio;
import mx.uv.fei.securevault.core.persistencia.UsuarioRepositorio;
import mx.uv.fei.securevault.core.servicio.ServicioAutenticacion;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.cripto.TokenJwtService;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static mx.uv.fei.securevault.core.CoreFixtures.base;
import static mx.uv.fei.securevault.core.CoreFixtures.ejecutar;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class GeneradorDemoTest {

    @ClassRule
    public static final TemporaryFolder TEMPORAL = new TemporaryFolder();

    private static final Instant AHORA = Instant.parse("2026-12-10T12:00:05Z");
    private static Path carpeta;
    private static DataSource datos;

    @BeforeClass
    public static void generarYDarDeAlta() throws Exception {
        carpeta = TEMPORAL.getRoot().toPath().resolve("demo");
        GeneradorDemo.generar(carpeta);
        datos = base();
        try (Connection c = datos.getConnection()) {
            for (String sentencia : texto("alta-usuarios.sql").split(";")) {
                if (sentencia.trim().startsWith("INSERT")) {
                    ejecutar(c, sentencia.trim());
                }
            }
        }
    }

    @Test
    public void lasTresCuentasIniciaSesionConSuContrasenaYPin() throws Exception {
        Map<String, String> core = entorno("core.env");
        Clock reloj = Clock.fixed(AHORA, ZoneOffset.UTC);
        TokenJwtService jwt = new TokenJwtService(Base64.getDecoder().decode(core.get("SECUREVAULT_JWT_KEY")), reloj);
        ServicioAutenticacion autenticacion = new ServicioAutenticacion(datos, new UsuarioRepositorio(),
                new TokenRevocadoRepositorio(), CifradorRepositorios.desdeEntorno(core),
                new BitacoraRepositorio(datos, reloj), jwt, reloj);
        String[] logins = {"operador", "supervisor", "auditor"};
        RolUsuario[] roles = {RolUsuario.OPERADOR, RolUsuario.AUTORIZADOR, RolUsuario.AUDITOR};
        for (int i = 0; i < logins.length; i++) {
            String token = autenticacion.iniciar(logins[i], credencial(logins[i], "contrasena").toCharArray(),
                    new PinMfa(pin(logins[i]).toCharArray()));
            assertEquals(roles[i], jwt.verificar(token).getRol());
        }
    }

    @Test
    public void cadaLlaveDeFirmaCorrespondeALaPublicaDadaDeAlta() throws Exception {
        for (String login : new String[] {"operador", "supervisor"}) {
            char[] clave = credencial(login, "llave").toCharArray();
            KeyStore almacen = KeyStore.getInstance("PKCS12");
            try (InputStream entrada = Files.newInputStream(carpeta.resolve(login + ".p12"))) {
                almacen.load(entrada, clave);
            }
            PrivateKey privada = (PrivateKey) almacen.getKey("firma", clave);
            try (Connection c = datos.getConnection(); Statement s = c.createStatement(); ResultSet fila =
                    s.executeQuery("SELECT clave_publica_rsa FROM usuarios WHERE login = '" + login + "'")) {
                assertTrue(fila.next());
                PublicKey publica = new FirmaDigitalRsa().cargarPublica(fila.getBytes(1));
                assertEquals(((RSAPrivateCrtKey) privada).getModulus(), ((RSAKey) publica).getModulus());
            }
        }
    }

    @Test
    public void cadaProgramaRecibeSoloSusLlavesYCoinciden() throws Exception {
        Map<String, String> core = entorno("core.env");
        Map<String, String> proxy = entorno("proxy.env");
        Map<String, String> cliente = entorno("cliente.env");
        assertEquals(core.get("SECUREVAULT_M2M_KEY"), proxy.get("SECUREVAULT_PROXY_PSK"));
        assertEquals(core.get("SECUREVAULT_M2M_RESPONSE_KEY"), proxy.get("SECUREVAULT_PROXY_RESPONSE_PSK"));
        assertEquals(core.get("SECUREVAULT_M2M_ACCESS_KEY_ID"), proxy.get("SECUREVAULT_PROXY_KEY_ID"));
        assertEquals(2, cliente.size());
        assertPareja(core.get("SECUREVAULT_CORE_LOGIN_RSA_PKCS8"),
                cliente.get("SECUREVAULT_CLIENT_CORE_LOGIN_PUBLIC_KEY"));
        assertPareja(proxy.get("SECUREVAULT_PROXY_RSA_PKCS8"), cliente.get("SECUREVAULT_CLIENT_PROXY_PUBLIC_KEY"));
        assertFalse(proxy.containsKey("SECUREVAULT_DB_AES_KEY"));
        assertFalse(core.containsKey("SECUREVAULT_DB_PASSWORD"));
    }

    @Test
    public void noSobrescribeLlavesNiEscribeDentroDeUnRepositorio() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> GeneradorDemo.generar(carpeta));
        Path repositorio = TEMPORAL.newFolder("repo").toPath();
        Files.createDirectory(repositorio.resolve(".git"));
        assertThrows(IllegalArgumentException.class, () -> GeneradorDemo.generar(repositorio.resolve("demo")));
        assertFalse(Files.exists(repositorio.resolve("demo")));
    }

    private static void assertPareja(String privada, String publica) throws Exception {
        FirmaDigitalRsa rsa = new FirmaDigitalRsa();
        assertEquals(((RSAKey) rsa.cargarPrivada(Base64.getDecoder().decode(privada))).getModulus(),
                ((RSAKey) rsa.cargarPublica(Base64.getDecoder().decode(publica))).getModulus());
    }

    private static String pin(String login) throws Exception {
        for (String linea : GeneradorDemo.pines(carpeta, AHORA).split("\n")) {
            if (linea.startsWith(login + " ")) {
                return linea.split(" +")[1];
            }
        }
        throw new AssertionError("Sin PIN para " + login);
    }

    private static String credencial(String login, String campo) throws Exception {
        for (String linea : texto("credenciales.txt").split("\n")) {
            String[] partes = linea.trim().split(" +");
            if (partes.length == 3 && partes[0].equals(login) && partes[1].equals(campo)) {
                return partes[2];
            }
        }
        throw new AssertionError("Sin " + campo + " de " + login);
    }

    private static Map<String, String> entorno(String archivo) throws Exception {
        Map<String, String> valores = new HashMap<>();
        List<String> lineas = Files.readAllLines(carpeta.resolve(archivo), StandardCharsets.UTF_8);
        for (String linea : lineas) {
            int igual = linea.indexOf('=');
            valores.put(linea.substring(0, igual), linea.substring(igual + 1));
        }
        return valores;
    }

    private static String texto(String archivo) throws Exception {
        return new String(Files.readAllBytes(carpeta.resolve(archivo)), StandardCharsets.UTF_8);
    }
}

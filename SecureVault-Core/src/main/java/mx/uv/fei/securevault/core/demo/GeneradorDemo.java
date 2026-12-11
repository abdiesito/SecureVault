package mx.uv.fei.securevault.core.demo;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyStore;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import mx.uv.fei.securevault.core.persistencia.CifradorRepositorios;
import mx.uv.fei.securevault.core.servicio.ServicioAutenticacion;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;

/**
 * Datos sintéticos para la demostración: tres cuentas, sus llaves y la
 * configuración de cada programa, siempre fuera del repositorio. RF-01, D-009c.
 */
public final class GeneradorDemo {

    private static final String[][] CUENTAS = {
        {"operador", "OPERADOR"}, {"supervisor", "SUPERVISOR"}, {"auditor", "AUDITOR"}
    };
    private static final int PERIODO = 30;
    private static final SecureRandom AZAR = new SecureRandom();

    private GeneradorDemo() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && "generar".equals(args[0])) {
            generar(Paths.get(args[1]));
            System.out.println("Archivos creados en " + Paths.get(args[1]).toAbsolutePath());
        } else if (args.length == 2 && "pin".equals(args[0])) {
            System.out.print(pines(Paths.get(args[1]), Instant.now()));
        } else {
            System.out.println("Uso: GeneradorDemo generar|pin <carpeta>");
        }
    }

    public static void generar(Path destino) throws Exception {
        Path carpeta = validar(destino);
        Files.createDirectories(carpeta);
        byte[] reposo = aleatorios();
        CifradorRepositorios cifrador = new CifradorRepositorios(reposo);
        StringBuilder sql = new StringBuilder("USE securevault;\n");
        StringBuilder credenciales = new StringBuilder("Datos de demostración. No subir ni compartir.\n\n");
        StringBuilder semillas = new StringBuilder();
        for (int i = 0; i < CUENTAS.length; i++) {
            String login = CUENTAS[i][0];
            String contrasena = palabra(10);
            PublicKey publica = login.equals("auditor")
                    ? new FirmaDigitalRsa().generarLlaves().getPublic()
                    : crearLlaveFirma(carpeta, login, credenciales);
            byte[] semilla = aleatorios();
            int id = i + 1;
            sql.append("INSERT INTO usuarios (id, login, nombre, apellido_paterno, correo, rol_codigo, ")
                    .append("verificador_contrasena, clave_publica_rsa, secreto_mfa_cifrado) VALUES (")
                    .append(id).append(", '").append(login).append("', 'Cuenta', 'Demostracion', '")
                    .append(login).append("@example.test', '").append(CUENTAS[i][1]).append("', ")
                    .append(hex(ServicioAutenticacion.crearVerificador(contrasena.toCharArray()))).append(", ")
                    .append(hex(publica.getEncoded())).append(", ")
                    .append(hex(cifrador.cifrar(semilla, "usuarios:" + id + ":mfa"))).append(");\n");
            credenciales.append(login).append(" contrasena ").append(contrasena).append('\n');
            semillas.append(login).append('=').append(base64(semilla)).append('\n');
        }
        escribir(carpeta, "alta-usuarios.sql", sql.toString());
        escribir(carpeta, "credenciales.txt", credenciales.toString());
        escribir(carpeta, "mfa.env", semillas.toString());
        escribir(carpeta, "respaldo.txt", "Documento de respaldo sintético para la demostración.\n");
        escribirEntornos(carpeta, reposo);
    }

    /** Código vigente de cada cuenta, con los segundos que le quedan. */
    public static String pines(Path carpeta, Instant ahora) throws IOException, GeneralSecurityException {
        long periodo = Math.floorDiv(ahora.getEpochSecond(), PERIODO);
        long restan = PERIODO - Math.floorMod(ahora.getEpochSecond(), PERIODO);
        StringBuilder salida = new StringBuilder();
        for (String linea : Files.readAllLines(carpeta.resolve("mfa.env"), StandardCharsets.UTF_8)) {
            int igual = linea.indexOf('=');
            byte[] semilla = Base64.getDecoder().decode(linea.substring(igual + 1));
            salida.append(String.format("%-10s %s  (quedan %d s)%n", linea.substring(0, igual),
                    codigo(semilla, periodo), restan));
        }
        return salida.toString().replace("\r", "");
    }

    private static Path validar(Path destino) {
        Path carpeta = destino.toAbsolutePath().normalize();
        if (Files.exists(carpeta)) {
            throw new IllegalArgumentException("La carpeta ya existe; no se sobrescriben llaves: " + carpeta);
        }
        for (Path padre = carpeta.getParent(); padre != null; padre = padre.getParent()) {
            if (Files.exists(padre.resolve(".git"))) {
                throw new IllegalArgumentException("Los secretos deben quedar fuera del repositorio: " + padre);
            }
        }
        return carpeta;
    }

    private static PublicKey crearLlaveFirma(Path carpeta, String login, StringBuilder credenciales)
            throws IOException, GeneralSecurityException, InterruptedException {
        String clave = palabra(8);
        Path archivo = carpeta.resolve(login + ".p12");
        ProcessBuilder herramienta = new ProcessBuilder(
                System.getProperty("java.home") + File.separator + "bin" + File.separator + "keytool",
                "-genkeypair", "-alias", "firma", "-keyalg", "RSA", "-keysize", "2048",
                "-sigalg", "SHA256withRSA", "-validity", "365", "-dname", "CN=" + login,
                "-storetype", "PKCS12", "-keystore", archivo.toString(),
                "-storepass:env", "SECUREVAULT_DEMO_P12", "-keypass:env", "SECUREVAULT_DEMO_P12").inheritIO();
        herramienta.environment().put("SECUREVAULT_DEMO_P12", clave);
        if (herramienta.start().waitFor() != 0) {
            throw new IOException("keytool no pudo crear " + archivo);
        }
        credenciales.append(login).append(" llave ").append(clave).append('\n');
        KeyStore almacen = KeyStore.getInstance("PKCS12");
        char[] secreto = clave.toCharArray();
        try (InputStream entrada = Files.newInputStream(archivo)) {
            almacen.load(entrada, secreto);
        } finally {
            Arrays.fill(secreto, '\0');
        }
        return almacen.getCertificate("firma").getPublicKey();
    }

    private static void escribirEntornos(Path carpeta, byte[] reposo) throws IOException, GeneralSecurityException {
        FirmaDigitalRsa rsa = new FirmaDigitalRsa();
        KeyPair acceso = rsa.generarLlaves();
        KeyPair proxy = rsa.generarLlaves();
        String ida = base64(aleatorios());
        String vuelta = base64(aleatorios());
        escribir(carpeta, "core.env", "SECUREVAULT_DB_AES_KEY=" + base64(reposo)
                + "\nSECUREVAULT_M2M_ACCESS_KEY_ID=proxy-demo"
                + "\nSECUREVAULT_M2M_KEY=" + ida
                + "\nSECUREVAULT_M2M_RESPONSE_KEY=" + vuelta
                + "\nSECUREVAULT_JWT_KEY=" + base64(aleatorios())
                + "\nSECUREVAULT_CORE_LOGIN_RSA_PKCS8=" + base64(acceso.getPrivate().getEncoded()) + "\n");
        escribir(carpeta, "proxy.env", "SECUREVAULT_PROXY_KEY_ID=proxy-demo"
                + "\nSECUREVAULT_PROXY_PSK=" + ida
                + "\nSECUREVAULT_PROXY_RESPONSE_PSK=" + vuelta
                + "\nSECUREVAULT_PROXY_RSA_PKCS8=" + base64(proxy.getPrivate().getEncoded()) + "\n");
        escribir(carpeta, "cliente.env",
                "SECUREVAULT_CLIENT_PROXY_PUBLIC_KEY=" + base64(proxy.getPublic().getEncoded())
                + "\nSECUREVAULT_CLIENT_CORE_LOGIN_PUBLIC_KEY=" + base64(acceso.getPublic().getEncoded()) + "\n");
    }

    private static String codigo(byte[] semilla, long periodo) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(semilla, "HmacSHA256"));
        byte[] resumen = mac.doFinal(ByteBuffer.allocate(8).putLong(periodo).array());
        int inicio = resumen[resumen.length - 1] & 15;
        return String.format("%06d", (ByteBuffer.wrap(resumen).getInt(inicio) & Integer.MAX_VALUE) % 1_000_000);
    }

    /** Solo minúsculas, para teclearla en el teclado virtual sin cambiar de panel. */
    private static String palabra(int longitud) {
        StringBuilder texto = new StringBuilder(longitud);
        for (int i = 0; i < longitud; i++) {
            texto.append((char) ('a' + AZAR.nextInt(26)));
        }
        return texto.toString();
    }

    private static byte[] aleatorios() {
        byte[] bytes = new byte[32];
        AZAR.nextBytes(bytes);
        return bytes;
    }

    private static String base64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static String hex(byte[] bytes) {
        StringBuilder texto = new StringBuilder("X'");
        for (byte b : bytes) {
            texto.append(String.format("%02X", b & 0xff));
        }
        return texto.append('\'').toString();
    }

    private static void escribir(Path carpeta, String nombre, String contenido) throws IOException {
        Files.write(carpeta.resolve(nombre), contenido.getBytes(StandardCharsets.UTF_8));
    }
}

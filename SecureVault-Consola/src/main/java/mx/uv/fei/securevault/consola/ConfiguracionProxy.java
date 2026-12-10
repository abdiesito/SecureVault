package mx.uv.fei.securevault.consola;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.interfaces.RSAKey;
import java.time.Clock;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;

import mx.uv.fei.securevault.protocolo.cripto.AutenticadorM2M;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;

public final class ConfiguracionProxy {

    private static final int TAMANO_BLOQUE_SHA256 = 64;

    private final int puertoCliente;
    private final int puertoCore;
    private final String hostEscucha;
    private final PrivateKey llavePrivada;
    private final AutenticadorM2M autenticadorPeticion;
    private final AutenticadorM2M autenticadorRespuesta;

    private ConfiguracionProxy(int puertoCliente, int puertoCore, String hostEscucha, PrivateKey llavePrivada,
            AutenticadorM2M autenticadorPeticion, AutenticadorM2M autenticadorRespuesta) {
        this.puertoCliente = puertoCliente;
        this.puertoCore = puertoCore;
        this.hostEscucha = hostEscucha;
        this.llavePrivada = llavePrivada;
        this.autenticadorPeticion = autenticadorPeticion;
        this.autenticadorRespuesta = autenticadorRespuesta;
    }

    static ConfiguracionProxy desdeEntorno(Map<String, String> entorno) {
        int puertoCliente = leerPuerto(entorno, "SECUREVAULT_PROXY_PORT", 8443);
        int puertoCore = leerPuerto(entorno, "SECUREVAULT_CORE_PORT", 9443);
        String hostEscucha = entorno.getOrDefault("SECUREVAULT_PROXY_BIND_HOST", "127.0.0.1").trim();
        if (hostEscucha.isEmpty()) {
            throw new IllegalArgumentException("SECUREVAULT_PROXY_BIND_HOST está vacío");
        }

        String id = leerObligatoria(entorno, "SECUREVAULT_PROXY_KEY_ID");
        PrivateKey llave = leerLlavePrivada(entorno);
        byte[] peticion = leerBase64(entorno, "SECUREVAULT_PROXY_PSK");
        byte[] respuesta = null;
        try {
            respuesta = leerBase64(entorno, "SECUREVAULT_PROXY_RESPONSE_PSK");
            if (clavesHmacEquivalentes(peticion, respuesta)) {
                throw new IllegalArgumentException("Las claves M2M de petición y respuesta deben ser distintas");
            }
            Clock reloj = Clock.systemUTC();
            return new ConfiguracionProxy(puertoCliente, puertoCore, hostEscucha, llave,
                    new AutenticadorM2M(id, peticion, reloj), new AutenticadorM2M(id, respuesta, reloj));
        } finally {
            Arrays.fill(peticion, (byte) 0);
            if (respuesta != null) {
                Arrays.fill(respuesta, (byte) 0);
            }
        }
    }

    private static boolean clavesHmacEquivalentes(byte[] peticion, byte[] respuesta) {
        byte[] bloquePeticion = new byte[TAMANO_BLOQUE_SHA256];
        byte[] bloqueRespuesta = new byte[TAMANO_BLOQUE_SHA256];
        try {
            prepararBloqueHmac(peticion, bloquePeticion);
            prepararBloqueHmac(respuesta, bloqueRespuesta);
            return MessageDigest.isEqual(bloquePeticion, bloqueRespuesta);
        } finally {
            Arrays.fill(bloquePeticion, (byte) 0);
            Arrays.fill(bloqueRespuesta, (byte) 0);
        }
    }

    private static void prepararBloqueHmac(byte[] clave, byte[] bloque) {
        if (clave.length <= bloque.length) {
            System.arraycopy(clave, 0, bloque, 0, clave.length);
            return;
        }

        byte[] resumen;
        try {
            resumen = MessageDigest.getInstance("SHA-256").digest(clave);
        } catch (NoSuchAlgorithmException noDisponible) {
            throw new IllegalStateException("SHA-256 no disponible", noDisponible);
        }
        try {
            System.arraycopy(resumen, 0, bloque, 0, resumen.length);
        } finally {
            Arrays.fill(resumen, (byte) 0);
        }
    }

    private static int leerPuerto(Map<String, String> entorno, String nombre, int predeterminado) {
        String valor = entorno.get(nombre);
        if (valor == null) {
            return predeterminado;
        }

        int puerto;
        try {
            puerto = Integer.parseInt(valor);
        } catch (NumberFormatException invalido) {
            throw new IllegalArgumentException(nombre + " debe ser un puerto numérico");
        }
        if (puerto < 1 || puerto > 65535) {
            throw new IllegalArgumentException(nombre + " debe estar entre 1 y 65535");
        }
        return puerto;
    }

    private static PrivateKey leerLlavePrivada(Map<String, String> entorno) {
        byte[] der = leerBase64(entorno, "SECUREVAULT_PROXY_RSA_PKCS8");
        try {
            PrivateKey llave = new FirmaDigitalRsa().cargarPrivada(der);
            if (((RSAKey) llave).getModulus().bitLength() != 2048) {
                throw new IllegalArgumentException("SECUREVAULT_PROXY_RSA_PKCS8 requiere una llave RSA de 2048 bits");
            }
            return llave;
        } catch (GeneralSecurityException invalida) {
            throw new IllegalArgumentException("SECUREVAULT_PROXY_RSA_PKCS8 requiere una llave RSA PKCS#8 válida");
        } finally {
            Arrays.fill(der, (byte) 0);
        }
    }

    private static byte[] leerBase64(Map<String, String> entorno, String nombre) {
        String valor = leerObligatoria(entorno, nombre);
        try {
            return Base64.getDecoder().decode(valor);
        } catch (IllegalArgumentException invalido) {
            throw new IllegalArgumentException(nombre + " requiere Base64 válido");
        }
    }

    private static String leerObligatoria(Map<String, String> entorno, String nombre) {
        String valor = entorno.get(nombre);
        if (valor == null || valor.trim().isEmpty()) {
            throw new IllegalArgumentException("Falta " + nombre);
        }
        return valor;
    }

    public int getPuertoCliente() {
        return puertoCliente;
    }

    public int getPuertoCore() {
        return puertoCore;
    }

    public String getHostEscucha() {
        return hostEscucha;
    }

    public PrivateKey getLlavePrivada() {
        return llavePrivada;
    }

    public AutenticadorM2M getAutenticadorPeticion() {
        return autenticadorPeticion;
    }

    public AutenticadorM2M getAutenticadorRespuesta() {
        return autenticadorRespuesta;
    }
}

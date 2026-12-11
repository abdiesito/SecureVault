package mx.uv.fei.securevault.cliente.utilidades;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;

import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;

/** Llaves públicas fijadas y privada de firma de cada persona. RF-01, RNF-01, D-006c. */
public final class GestorLlaves {

    private final PublicKey proxy;
    private final PublicKey login;

    private GestorLlaves(PublicKey proxy, PublicKey login) {
        this.proxy = proxy;
        this.login = login;
    }

    public static GestorLlaves desdeEntorno(Map<String, String> entorno) {
        return new GestorLlaves(publica(entorno, "SECUREVAULT_CLIENT_PROXY_PUBLIC_KEY"),
                publica(entorno, "SECUREVAULT_CLIENT_CORE_LOGIN_PUBLIC_KEY"));
    }

    public PublicKey proxy() {
        return proxy;
    }

    public PublicKey login() {
        return login;
    }

    /** Abre la privada de un PKCS#12 y borra la contraseña recibida. */
    public static PrivateKey cargarFirma(Path archivo, char[] contrasena)
            throws IOException, GeneralSecurityException {
        try (InputStream entrada = Files.newInputStream(archivo)) {
            KeyStore almacen = KeyStore.getInstance("PKCS12");
            almacen.load(entrada, contrasena);
            for (String alias : Collections.list(almacen.aliases())) {
                if (almacen.isKeyEntry(alias)) {
                    return validar(almacen.getKey(alias, contrasena));
                }
            }
            throw new GeneralSecurityException("El archivo no contiene una llave privada");
        } finally {
            Arrays.fill(contrasena, '\0');
        }
    }

    private static PrivateKey validar(Key llave) throws GeneralSecurityException {
        byte[] der = llave.getEncoded();
        try {
            return new FirmaDigitalRsa().cargarPrivada(der);
        } finally {
            Arrays.fill(der, (byte) 0);
        }
    }

    private static PublicKey publica(Map<String, String> entorno, String variable) {
        String valor = entorno.get(variable);
        String error = "Configura " + variable + " con la llave pública RSA-2048 en Base64.";
        if (valor == null) {
            throw new IllegalArgumentException(error);
        }
        try {
            return new FirmaDigitalRsa().cargarPublica(Base64.getDecoder().decode(valor.trim()));
        } catch (GeneralSecurityException | IllegalArgumentException invalida) {
            throw new IllegalArgumentException(error, invalida);
        }
    }
}

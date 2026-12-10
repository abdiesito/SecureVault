package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class HmacSha256 {

    private static final String ALGORITMO = "HmacSHA256";
    private static final int BYTES_MAC = 32;

    private final SecretKeySpec llave;

    HmacSha256(byte[] clave) {
        if (clave == null || clave.length < BYTES_MAC) {
            throw new IllegalArgumentException("HMAC-SHA256 requiere una llave de al menos 32 bytes");
        }
        llave = new SecretKeySpec(clave, ALGORITMO);
    }

    byte[] calcular(byte[] mensaje) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(ALGORITMO);
        mac.init(llave);
        return mac.doFinal(mensaje);
    }

    boolean verificar(byte[] mensaje, byte[] firma) throws GeneralSecurityException {
        return firma.length == BYTES_MAC && MessageDigest.isEqual(calcular(mensaje), firma);
    }
}

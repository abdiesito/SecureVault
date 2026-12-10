package mx.uv.fei.securevault.protocolo.cripto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class CriptoTestFixtures {

    private CriptoTestFixtures() {
    }

    static KeyPair generarLlavesRsa(int bits) throws GeneralSecurityException {
        KeyPairGenerator generador = KeyPairGenerator.getInstance("RSA");
        generador.initialize(bits);
        return generador.generateKeyPair();
    }

    static byte[] hmac(byte[] clave, String entrada) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(clave, "HmacSHA256"));
        return mac.doFinal(utf8(entrada));
    }

    static byte[] utf8(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8);
    }
}

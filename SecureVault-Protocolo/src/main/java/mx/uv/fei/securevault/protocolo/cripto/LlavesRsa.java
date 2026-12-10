package mx.uv.fei.securevault.protocolo.cripto;

import java.security.InvalidKeyException;
import java.security.Key;
import java.security.interfaces.RSAKey;

final class LlavesRsa {

    static final int BITS = 2048;

    private LlavesRsa() {
    }

    static int longitud(Key llave) throws InvalidKeyException {
        if (!(llave instanceof RSAKey) || !"RSA".equals(llave.getAlgorithm())) {
            throw new InvalidKeyException("Se requiere una llave RSA");
        }
        return ((RSAKey) llave).getModulus().bitLength();
    }

    static void validarFirma(Key llave) throws InvalidKeyException {
        if (longitud(llave) < BITS) {
            throw new InvalidKeyException("La firma requiere una llave RSA de al menos 2048 bits");
        }
    }
}

package mx.uv.fei.securevault.core.persistencia;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class CifradorRepositorios {

    private static final int BYTES_IV = 12;
    private static final int BITS_TAG = 128;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec clave;

    public CifradorRepositorios(byte[] clave) {
        if (clave == null || (clave.length != 16 && clave.length != 32)) {
            throw new IllegalArgumentException("La clave AES requiere 16 o 32 bytes");
        }
        this.clave = new SecretKeySpec(clave, "AES");
    }

    public static CifradorRepositorios desdeEntorno(Map<String, String> entorno) {
        String codificada = entorno.get("SECUREVAULT_DB_AES_KEY");
        if (codificada == null || codificada.isEmpty()) {
            throw new IllegalArgumentException("Falta SECUREVAULT_DB_AES_KEY");
        }
        byte[] bytes = Base64.getDecoder().decode(codificada);
        try {
            return new CifradorRepositorios(bytes);
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }

    public byte[] cifrar(byte[] claro, String contexto) throws GeneralSecurityException {
        byte[] iv = new byte[BYTES_IV];
        random.nextBytes(iv);
        byte[] cifrado = inicializar(Cipher.ENCRYPT_MODE, iv, contexto).doFinal(claro);
        return ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array();
    }

    public byte[] descifrar(byte[] envelope, String contexto) throws GeneralSecurityException {
        if (envelope == null || envelope.length < BYTES_IV + BITS_TAG / Byte.SIZE) {
            throw new GeneralSecurityException("Campo cifrado inválido");
        }
        byte[] iv = Arrays.copyOf(envelope, BYTES_IV);
        return inicializar(Cipher.DECRYPT_MODE, iv, contexto)
                .doFinal(envelope, BYTES_IV, envelope.length - BYTES_IV);
    }

    private Cipher inicializar(int modo, byte[] iv, String contexto) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(modo, clave, new GCMParameterSpec(BITS_TAG, iv));
        cipher.updateAAD(contexto.getBytes(StandardCharsets.UTF_8));
        return cipher;
    }
}

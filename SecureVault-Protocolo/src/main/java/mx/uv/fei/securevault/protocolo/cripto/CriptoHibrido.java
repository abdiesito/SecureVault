package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.Key;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.MGF1ParameterSpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;

import mx.uv.fei.securevault.protocolo.red.EnvoltorioClienteProxy;

public final class CriptoHibrido {

    private static final int BYTES_IV = 12;
    private static final int BYTES_LLAVE_AES = 16;
    private static final int BITS_ETIQUETA = 128;
    private static final OAEPParameterSpec OAEP = new OAEPParameterSpec(
            "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);

    private final SecureRandom aleatorio = new SecureRandom();

    public EnvoltorioClienteProxy cifrar(byte[] datos, PublicKey destinatario) throws GeneralSecurityException {
        Objects.requireNonNull(datos, "datos");
        Cipher rsa = rsa(Cipher.ENCRYPT_MODE, destinatario);
        byte[] llaveAes = new byte[BYTES_LLAVE_AES];
        byte[] iv = new byte[BYTES_IV];
        try {
            aleatorio.nextBytes(llaveAes);
            aleatorio.nextBytes(iv);
            byte[] cifrado = aes(Cipher.ENCRYPT_MODE, llaveAes, iv).doFinal(datos);
            Base64.Encoder base64 = Base64.getEncoder();
            return new EnvoltorioClienteProxy(base64.encodeToString(rsa.doFinal(llaveAes)),
                    base64.encodeToString(iv), base64.encodeToString(cifrado));
        } finally {
            Arrays.fill(llaveAes, (byte) 0);
        }
    }

    public byte[] descifrar(EnvoltorioClienteProxy sobre, PrivateKey destinatario)
            throws GeneralSecurityException {
        if (sobre == null) {
            throw new GeneralSecurityException("Sobre híbrido inválido");
        }
        byte[] iv = decodificar(sobre.getIvBase64());
        byte[] cifrado = decodificar(sobre.getPayloadCifradoBase64());
        byte[] llaveEnvuelta = decodificar(sobre.getLlaveAesCifradaBase64());
        if (iv.length != BYTES_IV || cifrado.length < BITS_ETIQUETA / Byte.SIZE
                || llaveEnvuelta.length != LlavesRsa.BITS / Byte.SIZE) {
            throw new GeneralSecurityException("Sobre híbrido inválido");
        }

        byte[] llaveAes = rsa(Cipher.DECRYPT_MODE, destinatario).doFinal(llaveEnvuelta);
        try {
            if (llaveAes.length != BYTES_LLAVE_AES) {
                throw new GeneralSecurityException("Sobre híbrido inválido");
            }
            return aes(Cipher.DECRYPT_MODE, llaveAes, iv).doFinal(cifrado);
        } finally {
            Arrays.fill(llaveAes, (byte) 0);
        }
    }

    private static Cipher rsa(int modo, Key llave) throws GeneralSecurityException {
        if (LlavesRsa.longitud(llave) != LlavesRsa.BITS) {
            throw new InvalidKeyException("El cifrado híbrido requiere una llave RSA de 2048 bits");
        }
        Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        rsa.init(modo, llave, OAEP);
        return rsa;
    }

    private static Cipher aes(int modo, byte[] llave, byte[] iv) throws GeneralSecurityException {
        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(modo, new SecretKeySpec(llave, "AES"), new GCMParameterSpec(BITS_ETIQUETA, iv));
        return aes;
    }

    private static byte[] decodificar(String valor) throws GeneralSecurityException {
        if (valor == null) {
            throw new GeneralSecurityException("Sobre híbrido inválido");
        }
        try {
            return Base64.getDecoder().decode(valor);
        } catch (IllegalArgumentException invalido) {
            throw new GeneralSecurityException("Sobre híbrido inválido");
        }
    }
}

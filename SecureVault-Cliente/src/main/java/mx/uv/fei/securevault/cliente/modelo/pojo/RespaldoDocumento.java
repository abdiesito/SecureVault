package mx.uv.fei.securevault.cliente.modelo.pojo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

import mx.uv.fei.securevault.protocolo.dominio.HashSha256;

/** Documento de respaldo que cabe en una trama del Proxy. RF-02, RNF-05, CU-02. */
public final class RespaldoDocumento {

    public static final int MAX_BYTES = 32 * 1024;

    private final byte[] contenido;

    private RespaldoDocumento(byte[] contenido) {
        this.contenido = contenido;
    }

    public static RespaldoDocumento de(byte[] contenido) {
        exigirTamano(contenido.length);
        return new RespaldoDocumento(contenido.clone());
    }

    public static RespaldoDocumento desde(Path archivo) throws IOException {
        exigirTamano(Files.size(archivo));
        return de(Files.readAllBytes(archivo));
    }

    public HashSha256 huella() {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte octeto : MessageDigest.getInstance("SHA-256").digest(contenido)) {
                hex.append(String.format("%02x", octeto & 0xff));
            }
            return new HashSha256(hex.toString());
        } catch (NoSuchAlgorithmException imposible) {
            throw new IllegalStateException("Falta SHA-256", imposible);
        }
    }

    public String base64() {
        return Base64.getEncoder().encodeToString(contenido);
    }

    private static void exigirTamano(long bytes) {
        if (bytes < 1 || bytes > MAX_BYTES) {
            throw new IllegalArgumentException("El respaldo debe pesar entre 1 byte y 32 KiB.");
        }
    }
}

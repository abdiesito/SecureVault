package mx.uv.fei.securevault.protocolo.dominio;

import java.util.Arrays;

/** Secreto de un solo uso. El llamador se encarga de borrar sus propios arreglos. */
public final class SecretoVolatil implements AutoCloseable {

    private final byte[] valor;
    private boolean cerrado;

    public SecretoVolatil(byte[] entrada) {
        if (entrada == null || entrada.length == 0) {
            throw new IllegalArgumentException("El secreto debe contener al menos un byte");
        }
        valor = entrada.clone();
    }

    public synchronized byte[] consumir() {
        if (cerrado) {
            throw new IllegalStateException("El secreto ya no está disponible");
        }
        try {
            return valor.clone();
        } finally {
            close();
        }
    }

    @Override
    public synchronized void close() {
        Arrays.fill(valor, (byte) 0);
        cerrado = true;
    }
}

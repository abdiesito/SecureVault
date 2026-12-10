package mx.uv.fei.securevault.protocolo.dominio;

import java.util.Arrays;

/** PIN de un solo uso. El llamador se encarga de borrar sus propios arreglos. */
public final class PinMfa implements AutoCloseable {

    private static final String FORMATO_INVALIDO = "El PIN MFA debe tener seis dígitos ASCII";

    private final char[] valor;
    private boolean cerrado;

    public PinMfa(char[] entrada) {
        if (entrada == null || entrada.length != 6) {
            throw new IllegalArgumentException(FORMATO_INVALIDO);
        }
        valor = entrada.clone();
        for (char digito : valor) {
            if (digito < '0' || digito > '9') {
                Arrays.fill(valor, '\0');
                throw new IllegalArgumentException(FORMATO_INVALIDO);
            }
        }
    }

    public synchronized char[] consumir() {
        if (cerrado) {
            throw new IllegalStateException("El PIN MFA ya no está disponible");
        }
        try {
            return valor.clone();
        } finally {
            close();
        }
    }

    @Override
    public synchronized void close() {
        Arrays.fill(valor, '\0');
        cerrado = true;
    }
}

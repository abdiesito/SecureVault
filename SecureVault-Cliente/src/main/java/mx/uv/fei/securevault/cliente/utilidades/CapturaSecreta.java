package mx.uv.fei.securevault.cliente.utilidades;

import java.util.Arrays;

/** Secreto capturado tecla por tecla sin pasar por String. RNF-06, CU-01. */
public final class CapturaSecreta {

    private final char[] memoria;
    private int cantidad;

    public CapturaSecreta() {
        this(new char[128]);
    }

    CapturaSecreta(char[] memoria) {
        this.memoria = memoria;
    }

    public void pulsar(char tecla) {
        if (tecla < ' ' || tecla > '~') {
            throw new IllegalArgumentException("Tecla no admitida");
        }
        if (cantidad < memoria.length) {
            memoria[cantidad++] = tecla;
        }
    }

    public void borrar() {
        if (cantidad > 0) {
            memoria[--cantidad] = '\0';
        }
    }

    public int cantidad() {
        return cantidad;
    }

    /** Entrega una copia, que quien la recibe debe borrar, y vacía la captura. */
    public char[] tomar() {
        if (cantidad == 0) {
            throw new IllegalStateException("No se ha capturado nada");
        }
        char[] copia = Arrays.copyOf(memoria, cantidad);
        limpiar();
        return copia;
    }

    public void limpiar() {
        Arrays.fill(memoria, '\0');
        cantidad = 0;
    }
}

package mx.uv.fei.securevault.cliente.utilidades;

import java.util.Arrays;

import mx.uv.fei.securevault.protocolo.dominio.PinMfa;

/** PIN de seis dígitos capturado con el teclado virtual. RF-01, RNF-06. */
public final class TecladoMfa {

    private final CapturaSecreta captura = new CapturaSecreta(new char[6]);

    public void pulsar(char digito) {
        if (digito < '0' || digito > '9') {
            throw new IllegalArgumentException("El PIN solo admite dígitos");
        }
        captura.pulsar(digito);
    }

    public void borrar() {
        captura.borrar();
    }

    public int cantidad() {
        return captura.cantidad();
    }

    public void limpiar() {
        captura.limpiar();
    }

    public PinMfa tomarPin() {
        if (captura.cantidad() != 6) {
            throw new IllegalStateException("El PIN requiere seis dígitos");
        }
        char[] digitos = captura.tomar();
        try {
            return new PinMfa(digitos);
        } finally {
            Arrays.fill(digitos, '\0');
        }
    }
}

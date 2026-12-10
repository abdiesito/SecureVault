package mx.uv.fei.securevault.protocolo.dominio;

import java.math.BigDecimal;

public final class MontoOrden {

    private static final BigDecimal TOPE = new BigDecimal("10000000.00");

    private final BigDecimal valor;

    public MontoOrden(BigDecimal valor) {
        if (valor == null || valor.signum() <= 0 || valor.scale() > 2 || valor.compareTo(TOPE) > 0) {
            throw new IllegalArgumentException("El monto debe ser positivo, tener hasta dos decimales y respetar el tope");
        }
        this.valor = valor;
    }

    public BigDecimal getValor() {
        return valor;
    }

    @Override
    public boolean equals(Object otro) {
        return otro instanceof MontoOrden && valor.compareTo(((MontoOrden) otro).valor) == 0;
    }

    @Override
    public int hashCode() {
        return valor.stripTrailingZeros().hashCode();
    }
}

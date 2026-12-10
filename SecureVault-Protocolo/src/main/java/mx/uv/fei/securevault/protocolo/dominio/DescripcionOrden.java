package mx.uv.fei.securevault.protocolo.dominio;

public final class DescripcionOrden {

    private final String valor;

    public DescripcionOrden(String valor) {
        if (valor == null || valor.length() < 5 || valor.length() > 250
                || valor.chars().anyMatch(caracter -> caracter <= 0x1F || caracter == 0x7F)) {
            throw new IllegalArgumentException("La descripción debe tener entre 5 y 250 caracteres sin controles ASCII");
        }
        this.valor = valor;
    }

    public String getValor() {
        return valor;
    }

    @Override
    public boolean equals(Object otro) {
        return otro instanceof DescripcionOrden && valor.equals(((DescripcionOrden) otro).valor);
    }

    @Override
    public int hashCode() {
        return valor.hashCode();
    }
}

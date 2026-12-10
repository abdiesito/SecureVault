package mx.uv.fei.securevault.protocolo.dominio;

public final class IdUsuario {

    private final int valor;

    public IdUsuario(int valor) {
        if (valor <= 0) {
            throw new IllegalArgumentException("El identificador de usuario debe ser positivo");
        }
        this.valor = valor;
    }

    public int getValor() {
        return valor;
    }

    @Override
    public boolean equals(Object otro) {
        return otro instanceof IdUsuario && valor == ((IdUsuario) otro).valor;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(valor);
    }
}

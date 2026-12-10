package mx.uv.fei.securevault.protocolo.dominio;

import java.util.regex.Pattern;

public final class HashSha256 {

    private static final Pattern FORMATO = Pattern.compile("[0-9a-f]{64}");

    private final String valor;

    public HashSha256(String valor) {
        if (valor == null || !FORMATO.matcher(valor).matches()) {
            throw new IllegalArgumentException("El hash SHA-256 debe tener 64 dígitos hexadecimales en minúsculas");
        }
        this.valor = valor;
    }

    public String getValor() {
        return valor;
    }

    @Override
    public boolean equals(Object otro) {
        return otro instanceof HashSha256 && valor.equals(((HashSha256) otro).valor);
    }

    @Override
    public int hashCode() {
        return valor.hashCode();
    }
}

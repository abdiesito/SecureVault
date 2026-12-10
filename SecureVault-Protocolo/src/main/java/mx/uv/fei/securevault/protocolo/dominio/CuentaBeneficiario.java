package mx.uv.fei.securevault.protocolo.dominio;

import java.util.regex.Pattern;

public final class CuentaBeneficiario {

    private static final Pattern FORMATO = Pattern.compile("[0-9]{18}");

    private final String valor;

    public CuentaBeneficiario(String valor) {
        if (valor == null || !FORMATO.matcher(valor).matches()) {
            throw new IllegalArgumentException("La cuenta beneficiaria debe tener 18 dígitos ASCII");
        }
        this.valor = valor;
    }

    public String getValor() {
        return valor;
    }

    @Override
    public boolean equals(Object otro) {
        return otro instanceof CuentaBeneficiario && valor.equals(((CuentaBeneficiario) otro).valor);
    }

    @Override
    public int hashCode() {
        return valor.hashCode();
    }
}

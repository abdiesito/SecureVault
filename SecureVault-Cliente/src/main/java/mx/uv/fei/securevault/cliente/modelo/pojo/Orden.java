package mx.uv.fei.securevault.cliente.modelo.pojo;

import java.math.BigDecimal;
import java.util.UUID;

import com.google.gson.JsonObject;
import mx.uv.fei.securevault.protocolo.dominio.CuentaBeneficiario;
import mx.uv.fei.securevault.protocolo.dominio.DescripcionOrden;
import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import mx.uv.fei.securevault.protocolo.dominio.MontoOrden;

/** Orden recibida, validada con las primitivas del dominio. RF-02, RF-03. */
public final class Orden {

    private final UUID id;
    private final int solicitanteId;
    private final String cuenta;
    private final BigDecimal monto;
    private final String descripcion;
    private final String huella;
    private final String firma;
    private final String estado;

    public Orden(JsonObject vista) {
        id = UUID.fromString(vista.get("id").getAsString());
        solicitanteId = vista.get("solicitanteId").getAsInt();
        cuenta = new CuentaBeneficiario(vista.get("cuentaBeneficiario").getAsString()).getValor();
        monto = new MontoOrden(vista.get("monto").getAsBigDecimal()).getValor().setScale(2);
        descripcion = new DescripcionOrden(vista.get("descripcion").getAsString()).getValor();
        huella = new HashSha256(vista.get("hashDocumento").getAsString()).getValor();
        firma = vista.get("firma").getAsString();
        estado = vista.get("estado").getAsString();
    }

    public UUID getId() {
        return id;
    }

    public int getSolicitanteId() {
        return solicitanteId;
    }

    public String getCuenta() {
        return cuenta;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getHuella() {
        return huella;
    }

    public String getFirma() {
        return firma;
    }

    public String getEstado() {
        return estado;
    }

    public String getResumen() {
        return "Cuenta: " + cuenta
                + "\nMonto: $" + monto.toPlainString()
                + "\nDescripción: " + descripcion
                + "\nSolicitante: usuario " + solicitanteId
                + "\nHuella del respaldo: " + huella
                + "\nEstado: " + estado;
    }
}

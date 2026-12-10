package mx.uv.fei.securevault.protocolo.cripto;

import java.time.Instant;
import java.util.Objects;

import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;

public final class RegistroBitacora {

    private final long id;
    private final Instant fecha;
    private final IdUsuario usuarioId;
    private final String accion;
    private final String detalle;
    private final HashSha256 hashAnterior;
    private final HashSha256 hash;

    public RegistroBitacora(long id, Instant fecha, IdUsuario usuarioId, String accion, String detalle,
            HashSha256 hashAnterior, HashSha256 hash) {
        if (id <= 0) {
            throw new IllegalArgumentException("El ID de bitácora debe ser positivo");
        }
        TextoCanonico.validarCampo(accion, "accion");
        this.id = id;
        this.fecha = Objects.requireNonNull(fecha, "fecha");
        this.usuarioId = usuarioId;
        this.accion = accion;
        this.detalle = Objects.requireNonNull(detalle, "detalle");
        this.hashAnterior = Objects.requireNonNull(hashAnterior, "hashAnterior");
        this.hash = Objects.requireNonNull(hash, "hash");
    }

    public long getId() {
        return id;
    }

    public Instant getFecha() {
        return fecha;
    }

    public IdUsuario getUsuarioId() {
        return usuarioId;
    }

    public String getAccion() {
        return accion;
    }

    public String getDetalle() {
        return detalle;
    }

    public HashSha256 getHashAnterior() {
        return hashAnterior;
    }

    public HashSha256 getHash() {
        return hash;
    }
}

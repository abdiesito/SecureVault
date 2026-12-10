package mx.uv.fei.securevault.protocolo.dominio;

import java.util.Objects;
import java.util.UUID;

/** Claims del token de acceso. En la frontera se obtienen mediante TokenJwtService.verificar. */
public final class TokenAcceso {

    private final UUID jti;
    private final IdUsuario sub;
    private final RolUsuario rol;
    private final long exp;

    public TokenAcceso(UUID jti, IdUsuario sub, RolUsuario rol, long exp) {
        if (exp <= 0) {
            throw new IllegalArgumentException("La fecha de expiración debe ser positiva");
        }
        this.jti = Objects.requireNonNull(jti, "jti");
        this.sub = Objects.requireNonNull(sub, "sub");
        this.rol = Objects.requireNonNull(rol, "rol");
        this.exp = exp;
    }

    public UUID getJti() {
        return jti;
    }

    public IdUsuario getSub() {
        return sub;
    }

    public RolUsuario getRol() {
        return rol;
    }

    public long getExp() {
        return exp;
    }
}

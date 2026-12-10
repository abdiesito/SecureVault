package mx.uv.fei.securevault.core.servicio;

import java.security.GeneralSecurityException;
import java.sql.SQLException;
import java.util.List;
import java.util.OptionalLong;

import mx.uv.fei.securevault.core.persistencia.BitacoraRepositorio;
import mx.uv.fei.securevault.protocolo.cripto.RegistroBitacora;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import mx.uv.fei.securevault.protocolo.dominio.TokenAcceso;

public final class ServicioAuditoria {

    private final BitacoraRepositorio bitacora;

    public ServicioAuditoria(BitacoraRepositorio bitacora) {
        this.bitacora = bitacora;
    }

    public OptionalLong auditar(TokenAcceso actor) throws GeneralSecurityException, SQLException {
        verificarAuditor(actor);
        return bitacora.transaccion(c -> {
            OptionalLong ruptura = bitacora.auditar(c);
            if (!ruptura.isPresent()) {
                bitacora.anexar(c, actor.getSub(), "AUDITAR_BITACORA", "ACEPTADA", null);
            }
            return ruptura;
        });
    }

    public List<RegistroBitacora> consultar(TokenAcceso actor) throws GeneralSecurityException, SQLException {
        verificarAuditor(actor);
        return bitacora.transaccion(c -> {
            List<RegistroBitacora> eventos = bitacora.consultar(c);
            bitacora.anexar(c, actor.getSub(), "CONSULTAR_BITACORA", "ACEPTADA", null);
            return eventos;
        });
    }

    private static void verificarAuditor(TokenAcceso actor) throws GeneralSecurityException {
        if (actor.getRol() != RolUsuario.AUDITOR) {
            throw new GeneralSecurityException("Operación denegada");
        }
    }
}

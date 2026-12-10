package mx.uv.fei.securevault.core.persistencia;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import mx.uv.fei.securevault.protocolo.dominio.TokenAcceso;

public final class TokenRevocadoRepositorio {

    public boolean revocado(Connection conexion, UUID jti) throws SQLException {
        try (PreparedStatement consulta = conexion.prepareStatement(
                "SELECT token_id FROM tokens_revocados WHERE token_id = ?")) {
            consulta.setBytes(1, OrdenRepositorio.bytesId(jti));
            try (ResultSet filas = consulta.executeQuery()) {
                return filas.next();
            }
        }
    }

    public void revocar(Connection conexion, TokenAcceso token) throws SQLException {
        try (PreparedStatement insercion = conexion.prepareStatement(
                "INSERT IGNORE INTO tokens_revocados (token_id, vence_en) VALUES (?, ?)")) {
            insercion.setBytes(1, OrdenRepositorio.bytesId(token.getJti()));
            insercion.setTimestamp(2, Timestamp.from(Instant.ofEpochSecond(token.getExp())), OrdenRepositorio.utc());
            int cambios = insercion.executeUpdate();
            if (cambios != 1 && !revocado(conexion, token.getJti())) {
                throw new SQLException("No se pudo confirmar la revocación");
            }
        }
    }
}

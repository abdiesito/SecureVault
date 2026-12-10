package mx.uv.fei.securevault.core.persistencia;

import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import javax.sql.DataSource;

import mx.uv.fei.securevault.protocolo.cripto.EncadenadorBitacora;
import mx.uv.fei.securevault.protocolo.cripto.RegistroBitacora;
import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;

public final class BitacoraRepositorio {

    private static final String BLOQUEO = "securevault.core.bitacora";
    private static final String CAMPOS = "SELECT secuencia, evento_en, actor_id, tipo, resultado, referencia, "
            + "hash_anterior, hash_evento FROM bitacora_seguridad";

    private final DataSource datos;
    private final Clock reloj;
    private final EncadenadorBitacora cadena = new EncadenadorBitacora();

    public BitacoraRepositorio(DataSource datos, Clock reloj) {
        this.datos = datos;
        this.reloj = reloj;
    }

    @FunctionalInterface
    public interface Trabajo<T> {
        T ejecutar(Connection conexion) throws SQLException, GeneralSecurityException;
    }

    @FunctionalInterface
    private interface Liberacion extends AutoCloseable {
        @Override
        void close() throws SQLException;
    }

    public <T> T transaccion(Trabajo<T> trabajo) throws SQLException, GeneralSecurityException {
        try (Connection c = datos.getConnection()) {
            if (!bloqueo(c, "SELECT GET_LOCK(?, 3)")) {
                throw new SQLException("Bitácora ocupada");
            }
            try (Liberacion liberar = () -> bloqueo(c, "SELECT RELEASE_LOCK(?)")) {
                c.setAutoCommit(false);
                try {
                    T resultado = trabajo.ejecutar(c);
                    c.commit();
                    return resultado;
                } catch (SQLException | GeneralSecurityException | RuntimeException fallo) {
                    try {
                        c.rollback();
                    } catch (SQLException reversion) {
                        fallo.addSuppressed(reversion);
                    }
                    throw fallo;
                }
            }
        }
    }

    private static boolean bloqueo(Connection c, String sql) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, BLOQUEO);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        }
    }

    public long anexar(Connection c, IdUsuario actor, String tipo, String resultado, UUID referencia)
            throws SQLException, GeneralSecurityException {
        if (c.getAutoCommit()) {
            throw new SQLException("Se requiere la transacción de bitácora");
        }
        long id = 1;
        HashSha256 anterior = EncadenadorBitacora.GENESIS;
        try (PreparedStatement p = c.prepareStatement(
                "SELECT secuencia, hash_evento FROM bitacora_seguridad ORDER BY secuencia DESC LIMIT 1");
                ResultSet rs = p.executeQuery()) {
            if (rs.next()) {
                id = Math.addExact(rs.getLong(1), 1);
                anterior = OrdenRepositorio.leerHash(rs.getBytes(2));
            }
        }
        Instant fecha = reloj.instant().truncatedTo(ChronoUnit.MICROS);
        RegistroBitacora evento = cadena.crear(id, fecha, actor, tipo, detalle(resultado, referencia), anterior);
        try (PreparedStatement p = c.prepareStatement("INSERT INTO bitacora_seguridad "
                + "(secuencia, evento_en, actor_id, tipo, resultado, referencia, hash_anterior, hash_evento) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            p.setLong(1, id);
            p.setTimestamp(2, Timestamp.from(fecha), OrdenRepositorio.utc());
            if (actor == null) {
                p.setNull(3, java.sql.Types.BIGINT);
            } else {
                p.setInt(3, actor.getValor());
            }
            p.setString(4, tipo);
            p.setString(5, resultado);
            p.setBytes(6, referencia == null ? null : OrdenRepositorio.bytesId(referencia));
            p.setBytes(7, OrdenRepositorio.bytesHash(anterior));
            p.setBytes(8, OrdenRepositorio.bytesHash(evento.getHash()));
            p.executeUpdate();
        }
        return id;
    }

    public OptionalLong auditar(Connection c) throws SQLException, GeneralSecurityException {
        long esperado = 1;
        HashSha256 anterior = EncadenadorBitacora.GENESIS;
        try (PreparedStatement p = c.prepareStatement(CAMPOS + " ORDER BY secuencia")) {
            p.setFetchSize(256);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    long id = rs.getLong("secuencia");
                    try {
                        RegistroBitacora actual = leer(rs);
                        if (id != esperado || !anterior.equals(actual.getHashAnterior())
                                || !cadena.crear(id, actual.getFecha(), actual.getUsuarioId(), actual.getAccion(),
                                        actual.getDetalle(), anterior).getHash().equals(actual.getHash())) {
                            return OptionalLong.of(id);
                        }
                        anterior = actual.getHash();
                        esperado++;
                    } catch (IllegalArgumentException datosAlterados) {
                        return OptionalLong.of(id);
                    }
                }
            }
        }
        return OptionalLong.empty();
    }

    public List<RegistroBitacora> consultar(Connection c) throws SQLException {
        List<RegistroBitacora> eventos = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement(CAMPOS + " ORDER BY secuencia DESC LIMIT 100");
                ResultSet rs = p.executeQuery()) {
            while (rs.next()) {
                eventos.add(leer(rs));
            }
        }
        return eventos;
    }

    private static RegistroBitacora leer(ResultSet rs) throws SQLException {
        int valor = rs.getInt("actor_id");
        IdUsuario actor = rs.wasNull() ? null : new IdUsuario(valor);
        byte[] referencia = rs.getBytes("referencia");
        return new RegistroBitacora(rs.getLong("secuencia"),
                rs.getTimestamp("evento_en", OrdenRepositorio.utc()).toInstant(), actor, rs.getString("tipo"),
                detalle(rs.getString("resultado"), referencia == null ? null : OrdenRepositorio.leerId(referencia)),
                OrdenRepositorio.leerHash(rs.getBytes("hash_anterior")),
                OrdenRepositorio.leerHash(rs.getBytes("hash_evento")));
    }

    private static String detalle(String resultado, UUID referencia) {
        if (!resultado.matches("[A-Z_]{1,24}")) {
            throw new IllegalArgumentException("Resultado de auditoría inválido");
        }
        return resultado + "|" + (referencia == null ? "" : referencia);
    }
}

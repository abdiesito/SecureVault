package mx.uv.fei.securevault.core.persistencia;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TimeZone;
import java.util.UUID;

import mx.uv.fei.securevault.protocolo.dominio.CuentaBeneficiario;
import mx.uv.fei.securevault.protocolo.dominio.DescripcionOrden;
import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import mx.uv.fei.securevault.protocolo.dominio.MontoOrden;

public final class OrdenRepositorio {

    private final CifradorRepositorios cifrador;

    public OrdenRepositorio(CifradorRepositorios cifrador) {
        this.cifrador = Objects.requireNonNull(cifrador);
    }

    public void insertar(Connection c, Orden orden) throws SQLException, GeneralSecurityException {
        byte[] datos = datos(orden);
        byte[] datosCifrados;
        try {
            datosCifrados = cifrador.cifrar(datos, contexto(orden.id, "datos"));
        } finally {
            Arrays.fill(datos, (byte) 0);
        }
        byte[] respaldoCifrado = cifrador.cifrar(orden.respaldo, contexto(orden.id, "respaldo"));
        try (PreparedStatement p = c.prepareStatement("INSERT INTO ordenes "
                + "(id, solicitante_id, datos_cifrados, respaldo_cifrado, huella_respaldo, firma_solicitante) "
                + "VALUES (?, ?, ?, ?, ?, ?)")) {
            p.setBytes(1, bytesId(orden.id));
            p.setInt(2, orden.solicitante.getValor());
            p.setBytes(3, datosCifrados);
            p.setBytes(4, respaldoCifrado);
            p.setBytes(5, bytesHash(orden.huella));
            p.setBytes(6, orden.firma);
            p.executeUpdate();
        }
    }

    public Optional<Orden> buscar(Connection c, UUID id) throws SQLException, GeneralSecurityException {
        try (PreparedStatement p = c.prepareStatement("SELECT solicitante_id, datos_cifrados, respaldo_cifrado, "
                + "huella_respaldo, firma_solicitante, estado FROM ordenes WHERE id = ?")) {
            p.setBytes(1, bytesId(id));
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? Optional.of(leer(rs, id)) : Optional.empty();
            }
        }
    }

    public List<UUID> listar(Connection c, IdUsuario solicitante) throws SQLException {
        String sql = solicitante == null
                ? "SELECT id FROM ordenes WHERE estado = 'PENDIENTE' ORDER BY creada_en, id LIMIT 100"
                : "SELECT id FROM ordenes WHERE solicitante_id = ? ORDER BY creada_en, id LIMIT 100";
        try (PreparedStatement p = c.prepareStatement(sql)) {
            if (solicitante != null) {
                p.setInt(1, solicitante.getValor());
            }
            List<UUID> ids = new ArrayList<>();
            try (ResultSet filas = p.executeQuery()) {
                while (filas.next()) {
                    ids.add(leerId(filas.getBytes(1)));
                }
            }
            return ids;
        }
    }

    public boolean resolver(Connection c, UUID id, IdUsuario supervisor, boolean aprobar, byte[] firma, Instant fecha)
            throws SQLException {
        try (PreparedStatement p = c.prepareStatement("UPDATE ordenes SET supervisor_id = ?, estado = ?, "
                + "firma_supervisor = ?, resuelta_en = ? WHERE id = ? AND estado = 'PENDIENTE' AND solicitante_id <> ?")) {
            p.setInt(1, supervisor.getValor());
            p.setString(2, aprobar ? "AUTORIZADA" : "RECHAZADA");
            p.setBytes(3, firma);
            p.setTimestamp(4, Timestamp.from(fecha), utc());
            p.setBytes(5, bytesId(id));
            p.setInt(6, supervisor.getValor());
            return p.executeUpdate() == 1;
        }
    }

    private Orden leer(ResultSet fila, UUID id) throws SQLException, GeneralSecurityException {
        byte[] datos = cifrador.descifrar(fila.getBytes("datos_cifrados"), contexto(id, "datos"));
        byte[] respaldo = null;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(datos))) {
            CuentaBeneficiario cuenta = new CuentaBeneficiario(in.readUTF());
            MontoOrden monto = new MontoOrden(new BigDecimal(in.readUTF()));
            DescripcionOrden descripcion = new DescripcionOrden(in.readUTF());
            if (in.read() != -1) {
                throw new GeneralSecurityException("Datos de orden inválidos");
            }
            respaldo = cifrador.descifrar(fila.getBytes("respaldo_cifrado"), contexto(id, "respaldo"));
            return new Orden(id, new IdUsuario(fila.getInt("solicitante_id")), cuenta, monto, descripcion,
                    leerHash(fila.getBytes("huella_respaldo")), respaldo, fila.getBytes("firma_solicitante"),
                    fila.getString("estado"));
        } catch (IOException | IllegalArgumentException invalido) {
            throw new GeneralSecurityException("Datos de orden inválidos");
        } finally {
            Arrays.fill(datos, (byte) 0);
            if (respaldo != null) {
                Arrays.fill(respaldo, (byte) 0);
            }
        }
    }

    private static byte[] datos(Orden orden) throws GeneralSecurityException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeUTF(orden.cuenta.getValor());
            out.writeUTF(orden.monto.getValor().toPlainString());
            out.writeUTF(orden.descripcion.getValor());
            return bytes.toByteArray();
        } catch (IOException invalido) {
            throw new GeneralSecurityException("Datos de orden inválidos");
        }
    }

    private static String contexto(UUID id, String campo) {
        return "ordenes:" + id + ":" + campo;
    }

    static byte[] bytesId(UUID id) {
        return ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array();
    }

    static UUID leerId(byte[] bytes) {
        ByteBuffer datos = ByteBuffer.wrap(bytes);
        return new UUID(datos.getLong(), datos.getLong());
    }

    public static byte[] bytesHash(HashSha256 hash) {
        byte[] resultado = new byte[32];
        String hex = hash.getValor();
        for (int i = 0; i < resultado.length; i++) {
            resultado[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        }
        return resultado;
    }

    static HashSha256 leerHash(byte[] bytes) {
        StringBuilder hex = new StringBuilder(64);
        for (byte b : bytes) {
            hex.append(Character.forDigit((b & 0xff) >>> 4, 16)).append(Character.forDigit(b & 15, 16));
        }
        return new HashSha256(hex.toString());
    }

    static Calendar utc() {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC"));
    }

    public static final class Orden {
        public final UUID id;
        public final IdUsuario solicitante;
        public final CuentaBeneficiario cuenta;
        public final MontoOrden monto;
        public final DescripcionOrden descripcion;
        public final HashSha256 huella;
        public final String estado;
        private final byte[] respaldo;
        private final byte[] firma;

        public Orden(UUID id, IdUsuario solicitante, CuentaBeneficiario cuenta, MontoOrden monto,
                DescripcionOrden descripcion, HashSha256 huella, byte[] respaldo, byte[] firma) {
            this(id, solicitante, cuenta, monto, descripcion, huella, respaldo, firma, "PENDIENTE");
        }

        private Orden(UUID id, IdUsuario solicitante, CuentaBeneficiario cuenta, MontoOrden monto,
                DescripcionOrden descripcion, HashSha256 huella, byte[] respaldo, byte[] firma, String estado) {
            this.id = Objects.requireNonNull(id);
            this.solicitante = Objects.requireNonNull(solicitante);
            this.cuenta = Objects.requireNonNull(cuenta);
            this.monto = Objects.requireNonNull(monto);
            this.descripcion = Objects.requireNonNull(descripcion);
            this.huella = Objects.requireNonNull(huella);
            this.respaldo = respaldo.clone();
            this.firma = firma.clone();
            this.estado = estado;
        }

        public byte[] respaldo() { return respaldo.clone(); }
        public byte[] firma() { return firma.clone(); }
    }
}

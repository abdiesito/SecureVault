package mx.uv.fei.securevault.core.persistencia;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;

public final class UsuarioRepositorio {

    private static final String CAMPOS = "SELECT id, rol_codigo, activo, verificador_contrasena, "
            + "clave_publica_rsa, secreto_mfa_cifrado FROM usuarios ";

    public Optional<Usuario> buscarLogin(Connection conexion, String login) throws SQLException {
        try (PreparedStatement p = conexion.prepareStatement(CAMPOS + "WHERE login = ?")) {
            p.setString(1, login);
            return leer(p);
        }
    }

    public Optional<Usuario> buscarId(Connection conexion, IdUsuario id) throws SQLException {
        try (PreparedStatement p = conexion.prepareStatement(CAMPOS + "WHERE id = ?")) {
            p.setInt(1, id.getValor());
            return leer(p);
        }
    }

    private static Optional<Usuario> leer(PreparedStatement p) throws SQLException {
        try (ResultSet rs = p.executeQuery()) {
            if (!rs.next()) {
                return Optional.empty();
            }
            String codigo = rs.getString("rol_codigo");
            RolUsuario rol;
            switch (codigo) {
                case "SUPERVISOR": rol = RolUsuario.AUTORIZADOR; break;
                case "OPERADOR": rol = RolUsuario.OPERADOR; break;
                case "AUDITOR": rol = RolUsuario.AUDITOR; break;
                default: throw new SQLException("Rol persistido inválido");
            }
            return Optional.of(new Usuario(new IdUsuario(rs.getInt("id")), rol, rs.getBoolean("activo"),
                    rs.getBytes("verificador_contrasena"), rs.getBytes("clave_publica_rsa"),
                    rs.getBytes("secreto_mfa_cifrado")));
        }
    }

    public static final class Usuario {
        public final IdUsuario id;
        public final RolUsuario rol;
        public final boolean activo;
        private final byte[] verificador;
        private final byte[] clavePublica;
        private final byte[] secretoMfa;

        private Usuario(IdUsuario id, RolUsuario rol, boolean activo, byte[] verificador,
                byte[] clavePublica, byte[] secretoMfa) {
            this.id = id;
            this.rol = rol;
            this.activo = activo;
            this.verificador = verificador;
            this.clavePublica = clavePublica;
            this.secretoMfa = secretoMfa;
        }

        public byte[] verificador() { return verificador.clone(); }
        public byte[] clavePublica() { return clavePublica.clone(); }
        public byte[] secretoMfa() { return secretoMfa.clone(); }
    }
}

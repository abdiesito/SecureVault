package mx.uv.fei.securevault.core.servicio;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;

import mx.uv.fei.securevault.core.persistencia.BitacoraRepositorio;
import mx.uv.fei.securevault.core.persistencia.CifradorRepositorios;
import mx.uv.fei.securevault.core.persistencia.TokenRevocadoRepositorio;
import mx.uv.fei.securevault.core.persistencia.UsuarioRepositorio;
import mx.uv.fei.securevault.core.persistencia.UsuarioRepositorio.Usuario;
import mx.uv.fei.securevault.protocolo.cripto.TokenJwtService;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.dominio.TokenAcceso;

public final class ServicioAutenticacion {

    private static final int SAL_BYTES = 16;
    private static final int HASH_BYTES = 32;
    private static final int ITERACIONES = 600_000;
    private static final int PERIODO = 30;
    private static final long VIGENCIA = 300;

    private final DataSource datos;
    private final UsuarioRepositorio usuarios;
    private final TokenRevocadoRepositorio revocados;
    private final CifradorRepositorios cifrador;
    private final BitacoraRepositorio bitacora;
    private final TokenJwtService jwt;
    private final Clock reloj;
    private final Map<IdUsuario, Long> pinUsado = new HashMap<>();

    public ServicioAutenticacion(DataSource datos, UsuarioRepositorio usuarios, TokenRevocadoRepositorio revocados,
            CifradorRepositorios cifrador, BitacoraRepositorio bitacora, TokenJwtService jwt, Clock reloj) {
        this.datos = datos;
        this.usuarios = usuarios;
        this.revocados = revocados;
        this.cifrador = cifrador;
        this.bitacora = bitacora;
        this.jwt = jwt;
        this.reloj = reloj;
    }

    public String iniciar(String login, char[] clave, PinMfa pin) throws SQLException, GeneralSecurityException {
        try (PinMfa uso = pin) {
            Usuario usuario;
            try (Connection c = datos.getConnection()) {
                usuario = usuarios.buscarLogin(c, login).orElse(null);
            }
            boolean claveCorrecta = verificarClave(clave, usuario == null ? null : usuario.verificador());
            boolean autorizado = usuario != null && usuario.activo && claveCorrecta && validarPin(usuario, uso);
            bitacora.transaccion(c -> bitacora.anexar(c, usuario == null ? null : usuario.id,
                    "LOGIN_MFA", autorizado ? "ACEPTADA" : "DENEGADA", null));
            if (!autorizado) {
                throw new GeneralSecurityException("Autenticación rechazada");
            }
            return jwt.emitir(usuario.id, usuario.rol, VIGENCIA);
        } finally {
            if (clave != null) {
                Arrays.fill(clave, '\0');
            }
        }
    }

    public TokenAcceso validarToken(String compacto) throws SQLException, GeneralSecurityException {
        TokenAcceso token = jwt.verificar(compacto);
        try (Connection c = datos.getConnection()) {
            Usuario usuario = usuarios.buscarId(c, token.getSub()).orElse(null);
            if (usuario == null || !usuario.activo || usuario.rol != token.getRol() || revocados.revocado(c, token.getJti())) {
                throw new GeneralSecurityException("Token rechazado");
            }
        }
        return token;
    }

    public void revocar(TokenAcceso token) throws SQLException, GeneralSecurityException {
        bitacora.transaccion(c -> {
            revocados.revocar(c, token);
            return bitacora.anexar(c, token.getSub(), "REVOCAR_TOKEN", "ACEPTADA", token.getJti());
        });
    }

    boolean validarPin(Usuario usuario, PinMfa pin) throws GeneralSecurityException {
        if (pin == null) {
            return false;
        }
        char[] recibido = pin.consumir();
        byte[] semilla = null;
        try {
            long periodo = Math.floorDiv(reloj.instant().getEpochSecond(), PERIODO);
            semilla = cifrador.descifrar(usuario.secretoMfa(), "usuarios:" + usuario.id.getValor() + ":mfa");
            return coincidePin(recibido, semilla, periodo) && reservarPin(usuario.id, periodo);
        } finally {
            Arrays.fill(recibido, '\0');
            if (semilla != null) {
                Arrays.fill(semilla, (byte) 0);
            }
        }
    }

    private synchronized boolean reservarPin(IdUsuario usuario, long periodo) {
        pinUsado.values().removeIf(usado -> usado < periodo);
        Long previo = pinUsado.putIfAbsent(usuario, periodo);
        return previo == null;
    }

    private static boolean coincidePin(char[] recibido, byte[] semilla, long periodo)
            throws GeneralSecurityException {
        if (semilla.length < 32) {
            throw new GeneralSecurityException("Semilla MFA inválida");
        }
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(semilla, "HmacSHA256"));
        byte[] digest = mac.doFinal(ByteBuffer.allocate(8).putLong(periodo).array());
        try {
            int inicio = digest[digest.length - 1] & 15;
            int codigo = (ByteBuffer.wrap(digest).getInt(inicio) & Integer.MAX_VALUE) % 1_000_000;
            int invalido = 0;
            for (int i = recibido.length - 1; i >= 0; i--) {
                invalido |= recibido[i] ^ ('0' + codigo % 10);
                codigo /= 10;
            }
            return invalido == 0;
        } finally {
            Arrays.fill(digest, (byte) 0);
        }
    }

    public static byte[] crearVerificador(char[] clave) throws GeneralSecurityException {
        if (clave == null || clave.length == 0 || clave.length > 128) {
            throw new IllegalArgumentException("Longitud de contraseña inválida");
        }
        byte[] sal = new byte[SAL_BYTES];
        new SecureRandom().nextBytes(sal);
        byte[] hash = derivar(clave, sal);
        try {
            return ByteBuffer.allocate(SAL_BYTES + HASH_BYTES).put(sal).put(hash).array();
        } finally {
            Arrays.fill(hash, (byte) 0);
        }
    }

    private static boolean verificarClave(char[] clave, byte[] guardado) throws GeneralSecurityException {
        if (clave == null || clave.length == 0 || clave.length > 128) {
            return false;
        }
        boolean valido = guardado != null && guardado.length == SAL_BYTES + HASH_BYTES;
        byte[] sal = valido ? Arrays.copyOf(guardado, SAL_BYTES) : new byte[SAL_BYTES];
        byte[] esperado = valido ? Arrays.copyOfRange(guardado, SAL_BYTES, SAL_BYTES + HASH_BYTES)
                : new byte[HASH_BYTES];
        byte[] calculado = derivar(clave, sal);
        try {
            return MessageDigest.isEqual(esperado, calculado) && valido;
        } finally {
            Arrays.fill(esperado, (byte) 0);
            Arrays.fill(calculado, (byte) 0);
            if (guardado != null) {
                Arrays.fill(guardado, (byte) 0);
            }
        }
    }

    private static byte[] derivar(char[] clave, byte[] sal) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(clave, sal, ITERACIONES, HASH_BYTES * Byte.SIZE);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}

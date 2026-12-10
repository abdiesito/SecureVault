package mx.uv.fei.securevault.core.servicio;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.SignatureException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import mx.uv.fei.securevault.core.persistencia.BitacoraRepositorio;
import mx.uv.fei.securevault.core.persistencia.OrdenRepositorio;
import mx.uv.fei.securevault.core.persistencia.OrdenRepositorio.Orden;
import mx.uv.fei.securevault.core.persistencia.UsuarioRepositorio;
import mx.uv.fei.securevault.core.persistencia.UsuarioRepositorio.Usuario;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import mx.uv.fei.securevault.protocolo.dominio.TokenAcceso;

public final class ServicioOrdenes {

    private final OrdenRepositorio ordenes;
    private final UsuarioRepositorio usuarios;
    private final BitacoraRepositorio bitacora;
    private final ServicioAutenticacion autenticacion;
    private final FirmaDigitalRsa rsa;
    private final Clock reloj;

    public ServicioOrdenes(OrdenRepositorio ordenes, UsuarioRepositorio usuarios, BitacoraRepositorio bitacora,
            ServicioAutenticacion autenticacion, FirmaDigitalRsa rsa, Clock reloj) {
        this.ordenes = ordenes;
        this.usuarios = usuarios;
        this.bitacora = bitacora;
        this.autenticacion = autenticacion;
        this.rsa = rsa;
        this.reloj = reloj;
    }

    public boolean registrar(TokenAcceso actor, Orden orden) throws GeneralSecurityException, SQLException {
        return bitacora.transaccion(c -> {
            boolean aceptada = actor.getRol() == RolUsuario.OPERADOR && actor.getSub().equals(orden.solicitante)
                    && firmaOrdenValida(c, orden) && !ordenes.buscar(c, orden.id).isPresent();
            if (aceptada) {
                ordenes.insertar(c, orden);
            }
            bitacora.anexar(c, actor.getSub(), "REGISTRAR_ORDEN", resultado(aceptada), orden.id);
            return aceptada;
        });
    }

    public boolean resolver(TokenAcceso actor, UUID ordenId, boolean aprobar, byte[] firma, PinMfa pin)
            throws GeneralSecurityException, SQLException {
        try (PinMfa uso = pin) {
            return bitacora.transaccion(c -> {
                boolean aceptada = actor.getRol() == RolUsuario.AUTORIZADOR
                        && autorizarResolucion(c, actor, ordenId, aprobar, firma, uso);
                if (aceptada) {
                    aceptada = ordenes.resolver(c, ordenId, actor.getSub(), aprobar, firma, reloj.instant());
                }
                bitacora.anexar(c, actor.getSub(), "RESOLVER_ORDEN", resultado(aceptada), ordenId);
                return aceptada;
            });
        }
    }

    private boolean autorizarResolucion(Connection c, TokenAcceso actor, UUID ordenId,
            boolean aprobar, byte[] firma, PinMfa pin) throws SQLException, GeneralSecurityException {
        Orden orden = ordenes.buscar(c, ordenId).orElse(null);
        if (orden == null || !"PENDIENTE".equals(orden.estado) || actor.getSub().equals(orden.solicitante)
                || !firmaOrdenValida(c, orden)) {
            return false;
        }
        Usuario supervisor = usuarios.buscarId(c, actor.getSub()).orElse(null);
        return supervisor != null && supervisor.activo && supervisor.rol == RolUsuario.AUTORIZADOR
                && firmaResolucionValida(supervisor, orden, aprobar, firma)
                && autenticacion.validarPin(supervisor, pin);
    }

    public List<UUID> listar(TokenAcceso actor) throws SQLException, GeneralSecurityException {
        verificarRolConsulta(actor);
        return bitacora.transaccion(c -> {
            List<UUID> ids = ordenes.listar(c, actor.getRol() == RolUsuario.OPERADOR ? actor.getSub() : null);
            bitacora.anexar(c, actor.getSub(), "LISTAR_ORDENES", "ACEPTADA", null);
            return ids;
        });
    }

    public Optional<Orden> consultar(TokenAcceso actor, UUID id) throws SQLException, GeneralSecurityException {
        verificarRolConsulta(actor);
        return bitacora.transaccion(c -> {
            Optional<Orden> resultado = ordenes.buscar(c, id);
            if (resultado.isPresent()) {
                Orden orden = resultado.get();
                boolean conAcceso = actor.getRol() == RolUsuario.OPERADOR
                        ? actor.getSub().equals(orden.solicitante) : "PENDIENTE".equals(orden.estado);
                if (!conAcceso || !firmaOrdenValida(c, orden)) {
                    resultado = Optional.empty();
                }
            }
            bitacora.anexar(c, actor.getSub(), "CONSULTAR_ORDEN", resultado(resultado.isPresent()), id);
            return resultado;
        });
    }

    private static void verificarRolConsulta(TokenAcceso actor) throws GeneralSecurityException {
        if (actor.getRol() != RolUsuario.OPERADOR && actor.getRol() != RolUsuario.AUTORIZADOR) {
            throw new GeneralSecurityException("Operación denegada");
        }
    }

    private boolean firmaOrdenValida(Connection c, Orden orden) throws GeneralSecurityException, SQLException {
        Usuario firmante = usuarios.buscarId(c, orden.solicitante).orElse(null);
        if (firmante == null || firmante.rol != RolUsuario.OPERADOR) {
            return false;
        }
        byte[] huella = MessageDigest.getInstance("SHA-256").digest(orden.respaldo());
        return MessageDigest.isEqual(huella, OrdenRepositorio.bytesHash(orden.huella))
                && rsa.verificarOrden(orden.id, orden.solicitante, orden.cuenta, orden.monto, orden.descripcion,
                        orden.huella, orden.firma(), rsa.cargarPublica(firmante.clavePublica()));
    }

    private boolean firmaResolucionValida(Usuario supervisor, Orden orden, boolean aprobar, byte[] firma)
            throws GeneralSecurityException {
        if (firma == null) {
            return false;
        }
        Signature verificador = Signature.getInstance("SHA256withRSA");
        verificador.initVerify(rsa.cargarPublica(supervisor.clavePublica()));
        String canonico = "RESOLUCION_V1|" + orden.id + "|" + Base64.getEncoder().encodeToString(orden.firma())
                + "|" + supervisor.id.getValor() + "|" + (aprobar ? "AUTORIZADA" : "RECHAZADA");
        verificador.update(canonico.getBytes(StandardCharsets.UTF_8));
        try {
            return verificador.verify(firma);
        } catch (SignatureException invalida) {
            return false;
        }
    }

    private static String resultado(boolean aceptada) {
        return aceptada ? "ACEPTADA" : "DENEGADA";
    }
}

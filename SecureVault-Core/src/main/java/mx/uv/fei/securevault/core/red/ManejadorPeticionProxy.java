package mx.uv.fei.securevault.core.red;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.core.persistencia.OrdenRepositorio.Orden;
import mx.uv.fei.securevault.core.servicio.ServicioAuditoria;
import mx.uv.fei.securevault.core.servicio.ServicioAutenticacion;
import mx.uv.fei.securevault.core.servicio.ServicioOrdenes;
import mx.uv.fei.securevault.protocolo.cripto.AutenticadorM2M;
import mx.uv.fei.securevault.protocolo.cripto.CriptoHibrido;
import mx.uv.fei.securevault.protocolo.cripto.RegistroBitacora;
import mx.uv.fei.securevault.protocolo.dominio.CuentaBeneficiario;
import mx.uv.fei.securevault.protocolo.dominio.DescripcionOrden;
import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import mx.uv.fei.securevault.protocolo.dominio.MontoOrden;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.dominio.TokenAcceso;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioClienteProxy;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioProxyCore;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

public final class ManejadorPeticionProxy {

    private static final int MAX_NONCES = 4096;
    private static final int MAX_LONGITUD_NONCE = 128;
    private static final long TOLERANCIA_MS = 30_000;

    private final AutenticadorM2M entrada;
    private final AutenticadorM2M salida;
    private final ServicioAutenticacion autenticacion;
    private final ServicioOrdenes ordenes;
    private final ServicioAuditoria auditoria;
    private final PrivateKey login;
    private final Clock reloj;
    private final Gson gson = new Gson();
    private final CriptoHibrido hibrido = new CriptoHibrido();
    private final Map<String, Long> nonces = new HashMap<>();

    public ManejadorPeticionProxy(AutenticadorM2M entrada, AutenticadorM2M salida,
            ServicioAutenticacion autenticacion, ServicioOrdenes ordenes,
            ServicioAuditoria auditoria, PrivateKey login, Clock reloj) {
        this.entrada = entrada;
        this.salida = salida;
        this.autenticacion = autenticacion;
        this.ordenes = ordenes;
        this.auditoria = auditoria;
        this.login = login;
        this.reloj = reloj;
    }

    public RespuestaServidor procesar(EnvoltorioProxyCore sobre) throws GeneralSecurityException {
        if (sobre == null || sobre.getNonce() == null || sobre.getNonce().length() > MAX_LONGITUD_NONCE
                || !entrada.verificar(sobre) || !reservar(sobre)) {
            throw new GeneralSecurityException("Sobre M2M rechazado");
        }
        try {
            PeticionInterna peticion = gson.fromJson(sobre.getPayloadJson(), PeticionInterna.class);
            if (peticion == null || peticion.getAccion() == null) {
                return respuesta(400, "Petición inválida", null);
            }
            if (peticion.getAccion() == AccionProtocolo.LOGIN_MFA) {
                return iniciar(objeto(peticion.getPayloadJson()));
            }
            TokenAcceso token;
            try {
                token = autenticacion.validarToken(peticion.getTokenAcceso());
            } catch (GeneralSecurityException invalido) {
                return respuesta(401, "Token rechazado", null);
            }
            return despachar(peticion.getAccion(), token, objeto(peticion.getPayloadJson()));
        } catch (SQLException baseNoDisponible) {
            return respuesta(503, "Servicio no disponible", null);
        } catch (JsonParseException | IllegalArgumentException | IllegalStateException | IOException invalida) {
            return respuesta(400, "Petición inválida", null);
        } catch (GeneralSecurityException denegada) {
            return respuesta(403, "Operación denegada", null);
        }
    }

    public EnvoltorioProxyCore responder(EnvoltorioProxyCore peticion) throws GeneralSecurityException {
        RespuestaServidor respuesta = procesar(peticion);
        return salida.firmar(peticion.getNonce(), gson.toJson(respuesta));
    }

    private synchronized boolean reservar(EnvoltorioProxyCore sobre) {
        long ahora = reloj.millis();
        nonces.values().removeIf(vence -> vence < ahora);
        if (nonces.size() >= MAX_NONCES) {
            return false;
        }
        return nonces.putIfAbsent(sobre.getNonce(), Math.addExact(sobre.getTimestampEpochMs(), TOLERANCIA_MS)) == null;
    }

    private RespuestaServidor despachar(AccionProtocolo accion, TokenAcceso actor, JsonObject json)
            throws SQLException, GeneralSecurityException, IOException {
        switch (accion) {
            case REGISTRAR_ORDEN:
                return resultadoOperacion(ordenes.registrar(actor, orden(actor, json)));
            case LISTAR_ORDENES:
                return listar(actor, json);
            case RESOLVER_ORDEN:
                return resolver(actor, json);
            case CONSULTAR_BITACORA:
                return consultarBitacora(actor);
            case AUDITAR_BITACORA:
                OptionalLong ruptura = auditoria.auditar(actor);
                JsonObject auditoriaJson = new JsonObject();
                auditoriaJson.addProperty("integra", !ruptura.isPresent());
                if (ruptura.isPresent()) {
                    auditoriaJson.addProperty("id_evento", ruptura.getAsLong());
                }
                return respuesta(200, "Auditoría completada", auditoriaJson);
            case REVOCAR_TOKEN:
                autenticacion.revocar(actor);
                return respuesta(200, "Token revocado", null);
            default:
                return respuesta(400, "Acción inválida", null);
        }
    }

    private RespuestaServidor iniciar(JsonObject json) throws SQLException, IOException {
        byte[] claro = null;
        char[] contrasena = null;
        try {
            claro = descifrar(json, "credenciales");
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(claro))) {
                String usuario = in.readUTF();
                int longitud = in.readUnsignedShort();
                if (!usuario.matches("[A-Za-z0-9_.-]{1,64}") || longitud == 0 || longitud > 128) {
                    throw new IllegalArgumentException("Formato de credenciales inválido");
                }
                contrasena = new char[longitud];
                for (int i = 0; i < longitud; i++) {
                    contrasena[i] = in.readChar();
                }
                try (PinMfa pin = leerPin(in)) {
                    exigirFin(in);
                    JsonObject resultado = new JsonObject();
                    resultado.addProperty("tokenAcceso", autenticacion.iniciar(usuario, contrasena, pin));
                    return respuesta(200, "Autenticación aceptada", resultado);
                }
            }
        } catch (GeneralSecurityException invalida) {
            return respuesta(401, "Autenticación rechazada", null);
        } finally {
            if (contrasena != null) {
                Arrays.fill(contrasena, '\0');
            }
            if (claro != null) {
                Arrays.fill(claro, (byte) 0);
            }
        }
    }

    private RespuestaServidor resolver(TokenAcceso actor, JsonObject json)
            throws GeneralSecurityException, SQLException, IOException {
        UUID id = UUID.fromString(texto(json, "id"));
        JsonElement decision = campo(json, "aprobar");
        if (!decision.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException("Decisión inválida");
        }
        byte[] firma = binario(json, "firma");
        byte[] claro = descifrar(json, "pinCifrado");
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(claro)); PinMfa pin = leerPin(in)) {
            exigirFin(in);
            return resultadoOperacion(ordenes.resolver(actor, id, decision.getAsBoolean(), firma, pin));
        } finally {
            Arrays.fill(claro, (byte) 0);
        }
    }

    private RespuestaServidor listar(TokenAcceso actor, JsonObject json) throws SQLException, GeneralSecurityException {
        if (!json.has("id")) {
            return respuesta(200, "Órdenes", gson.toJsonTree(ordenes.listar(actor)));
        }
        Optional<Orden> resultado = ordenes.consultar(actor, UUID.fromString(texto(json, "id")));
        if (!resultado.isPresent()) {
            return respuesta(404, "Orden no disponible", null);
        }
        Orden orden = resultado.get();
        JsonObject vista = new JsonObject();
        vista.addProperty("id", orden.id.toString());
        vista.addProperty("solicitanteId", orden.solicitante.getValor());
        vista.addProperty("cuentaBeneficiario", orden.cuenta.getValor());
        vista.addProperty("monto", orden.monto.getValor());
        vista.addProperty("descripcion", orden.descripcion.getValor());
        vista.addProperty("hashDocumento", orden.huella.getValor());
        vista.addProperty("firma", Base64.getEncoder().encodeToString(orden.firma()));
        vista.addProperty("estado", orden.estado);
        return respuesta(200, "Orden", vista);
    }

    private RespuestaServidor consultarBitacora(TokenAcceso actor) throws SQLException, GeneralSecurityException {
        JsonArray eventos = new JsonArray();
        for (RegistroBitacora registro : auditoria.consultar(actor)) {
            JsonObject evento = new JsonObject();
            evento.addProperty("id_evento", registro.getId());
            evento.addProperty("fecha", registro.getFecha().toString());
            if (registro.getUsuarioId() != null) {
                evento.addProperty("usuarioId", registro.getUsuarioId().getValor());
            }
            evento.addProperty("accion", registro.getAccion());
            evento.addProperty("detalle", registro.getDetalle());
            evento.addProperty("hashAnterior", registro.getHashAnterior().getValor());
            evento.addProperty("hashActual", registro.getHash().getValor());
            eventos.add(evento);
        }
        return respuesta(200, "Bitácora", eventos);
    }

    private static Orden orden(TokenAcceso actor, JsonObject contenido) {
        return new Orden(UUID.fromString(texto(contenido, "id")), actor.getSub(),
                new CuentaBeneficiario(texto(contenido, "cuentaBeneficiario")),
                new MontoOrden(campo(contenido, "monto").getAsBigDecimal()),
                new DescripcionOrden(texto(contenido, "descripcion")),
                new HashSha256(texto(contenido, "hashDocumento")),
                binario(contenido, "respaldo"), binario(contenido, "firma"));
    }

    private byte[] descifrar(JsonObject json, String campo) throws GeneralSecurityException {
        JsonElement elemento = json.get(campo);
        if (elemento == null || !elemento.isJsonObject()) {
            throw new IllegalArgumentException("Sobre requerido");
        }
        return hibrido.descifrar(gson.fromJson(elemento, EnvoltorioClienteProxy.class), login);
    }

    private static PinMfa leerPin(DataInputStream in) throws IOException {
        char[] digitos = new char[6];
        try {
            for (int i = 0; i < digitos.length; i++) {
                digitos[i] = in.readChar();
            }
            return new PinMfa(digitos);
        } finally {
            Arrays.fill(digitos, '\0');
        }
    }

    private static void exigirFin(DataInputStream in) throws IOException {
        if (in.read() != -1) {
            throw new IOException("Datos adicionales en credenciales");
        }
    }

    private static JsonObject objeto(String json) {
        return json == null ? new JsonObject() : JsonParser.parseString(json).getAsJsonObject();
    }

    private static JsonElement campo(JsonObject json, String nombre) {
        JsonElement valor = json.get(nombre);
        if (valor == null || !valor.isJsonPrimitive()) {
            throw new IllegalArgumentException("Campo requerido");
        }
        return valor;
    }

    private static String texto(JsonObject json, String nombre) {
        JsonElement valor = campo(json, nombre);
        if (!valor.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Campo de texto inválido");
        }
        return valor.getAsString();
    }

    private static byte[] binario(JsonObject json, String nombre) {
        return Base64.getDecoder().decode(texto(json, nombre));
    }

    private static RespuestaServidor resultadoOperacion(boolean exito) {
        return exito ? respuesta(200, "Operación aceptada", null) : respuesta(403, "Operación denegada", null);
    }

    private static RespuestaServidor respuesta(int codigo, String mensaje, JsonElement datos) {
        return new RespuestaServidor(codigo >= 200 && codigo < 300, codigo, mensaje,
                datos == null ? null : datos.toString());
    }
}

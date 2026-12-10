package mx.uv.fei.securevault.consola;

import java.io.IOException;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.interfaces.RSAKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import mx.uv.fei.securevault.protocolo.cripto.CriptoHibrido;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioClienteProxy;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioProxyCore;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

public final class PuenteProxyCore {

    private static final int MAX_TRAMA_CORE = 256 * 1024;
    private static final int PLAZO_MS = 3000;

    private final ConfiguracionProxy configuracion;
    private final Gson gson = new Gson();
    private final CriptoHibrido hibrido = new CriptoHibrido();
    private final LectorTramaAcotada tramasCore = new LectorTramaAcotada(MAX_TRAMA_CORE);

    public PuenteProxyCore(ConfiguracionProxy configuracion) {
        this.configuracion = configuracion;
    }

    public byte[] reenviar(byte[] trama) throws IOException, GeneralSecurityException {
        JsonObject campos = leerObjeto(decodificarUtf8(trama));
        EnvoltorioClienteProxy sobre = new EnvoltorioClienteProxy(texto(campos, "llaveAesCifradaBase64"),
                texto(campos, "ivBase64"), texto(campos, "payloadCifradoBase64"));
        JsonObject solicitud = abrirSolicitud(sobre);
        PublicKey destinatario = destinatario(solicitud);
        String desafio = texto(solicitud, "nonceRespuesta");
        validarDesafio(desafio);

        PeticionInterna peticion;
        try {
            AccionProtocolo accion = AccionProtocolo.valueOf(texto(solicitud, "accion"));
            peticion = new PeticionInterna(accion, textoOpcional(solicitud, "tokenAcceso"),
                    textoOpcional(solicitud, "payloadJson"));
        } catch (IllegalArgumentException invalida) {
            throw new GeneralSecurityException("Acción inválida");
        }

        RespuestaServidor respuesta = consultarCore(peticion);
        byte[] cifrada = cifrarRespuesta(respuesta, desafio, destinatario);
        if (cifrada.length <= LectorTramaAcotada.MAX_TRAMA_CLIENTE) {
            return cifrada;
        }

        RespuestaServidor sinDatos = new RespuestaServidor(false, 502, "La respuesta excede el límite de trama", null);
        return cifrarRespuesta(sinDatos, desafio, destinatario);
    }

    private byte[] cifrarRespuesta(RespuestaServidor respuesta, String desafio, PublicKey destinatario)
            throws GeneralSecurityException {
        JsonObject cuerpo = new JsonObject();
        cuerpo.addProperty("nonceRespuesta", desafio);
        cuerpo.add("respuesta", gson.toJsonTree(respuesta));
        byte[] claro = serializar(cuerpo);
        try {
            return serializar(hibrido.cifrar(claro, destinatario));
        } finally {
            Arrays.fill(claro, (byte) 0);
        }
    }

    private JsonObject abrirSolicitud(EnvoltorioClienteProxy sobre) throws IOException, GeneralSecurityException {
        byte[] claro = hibrido.descifrar(sobre, configuracion.getLlavePrivada());
        try {
            return leerObjeto(decodificarUtf8(claro));
        } finally {
            Arrays.fill(claro, (byte) 0);
        }
    }

    private RespuestaServidor consultarCore(PeticionInterna peticion) throws IOException, GeneralSecurityException {
        String nonce = UUID.randomUUID().toString();
        EnvoltorioProxyCore firmado = configuracion.getAutenticadorPeticion().firmar(nonce, gson.toJson(peticion));

        JsonObject recibido;
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", configuracion.getPuertoCore()), PLAZO_MS);
            tramasCore.escribir(socket.getOutputStream(), serializar(firmado));
            recibido = leerObjeto(decodificarUtf8(tramasCore.leer(socket, PLAZO_MS)));
        }

        EnvoltorioProxyCore sobre = new EnvoltorioProxyCore(texto(recibido, "accessKeyId"),
                entero(recibido, "timestampEpochMs"), texto(recibido, "nonce"),
                texto(recibido, "payloadJson"), texto(recibido, "hmacSha256Base64"));
        if (!nonce.equals(sobre.getNonce()) || !configuracion.getAutenticadorRespuesta().verificar(sobre)) {
            throw new GeneralSecurityException("Respuesta M2M rechazada");
        }

        JsonObject campos = leerObjeto(sobre.getPayloadJson());
        JsonElement exito = campos.get("exito");
        long estado = entero(campos, "codigoEstado");
        if (exito == null || !exito.isJsonPrimitive() || !exito.getAsJsonPrimitive().isBoolean()
                || estado < Integer.MIN_VALUE || estado > Integer.MAX_VALUE) {
            throw new IOException("Respuesta del Core inválida");
        }
        return new RespuestaServidor(exito.getAsBoolean(), (int) estado, texto(campos, "mensaje"),
                textoOpcional(campos, "datosJson"));
    }

    private static PublicKey destinatario(JsonObject solicitud) throws IOException, GeneralSecurityException {
        byte[] der = decodificarBase64(texto(solicitud, "llaveRespuestaRsaBase64"));
        PublicKey llave = new FirmaDigitalRsa().cargarPublica(der);
        if (((RSAKey) llave).getModulus().bitLength() != 2048) {
            throw new GeneralSecurityException("Llave de respuesta inválida");
        }
        return llave;
    }

    private static void validarDesafio(String desafio) throws GeneralSecurityException {
        byte[] bytes = decodificarBase64(desafio);
        if (bytes.length != 32) {
            throw new GeneralSecurityException("Desafío de respuesta inválido");
        }
    }

    private static byte[] decodificarBase64(String valor) throws GeneralSecurityException {
        try {
            return Base64.getDecoder().decode(valor);
        } catch (IllegalArgumentException invalido) {
            throw new GeneralSecurityException("Valor Base64 inválido");
        }
    }

    private byte[] serializar(Object valor) {
        return gson.toJson(valor).getBytes(StandardCharsets.UTF_8);
    }

    private static String decodificarUtf8(byte[] bytes) throws IOException {
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
    }

    private static JsonObject leerObjeto(String json) throws IOException {
        try (JsonReader lector = new JsonReader(new StringReader(json))) {
            JsonObject campos = new JsonObject();
            lector.beginObject();
            while (lector.hasNext()) {
                String nombre = lector.nextName();
                if (campos.has(nombre)) {
                    throw new IOException("Campo JSON repetido");
                }
                campos.add(nombre, leerValor(lector));
            }
            lector.endObject();
            if (lector.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Contenido después del objeto JSON");
            }
            return campos;
        } catch (IllegalStateException | NumberFormatException invalido) {
            throw new IOException("Objeto JSON inválido");
        }
    }

    private static JsonElement leerValor(JsonReader lector) throws IOException {
        switch (lector.peek()) {
            case STRING:
                return new JsonPrimitive(lector.nextString());
            case NUMBER:
                return new JsonPrimitive(Long.parseLong(lector.nextString()));
            case BOOLEAN:
                return new JsonPrimitive(lector.nextBoolean());
            case NULL:
                lector.nextNull();
                return JsonNull.INSTANCE;
            default:
                throw new IOException("Tipo de campo JSON inválido");
        }
    }

    private static String texto(JsonObject objeto, String campo) throws IOException {
        String valor = textoOpcional(objeto, campo);
        if (valor == null) {
            throw new IOException("Falta un campo de texto obligatorio");
        }
        return valor;
    }

    private static String textoOpcional(JsonObject objeto, String campo) throws IOException {
        JsonElement valor = objeto.get(campo);
        if (valor == null || valor.isJsonNull()) {
            return null;
        }
        if (!valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isString()) {
            throw new IOException("Tipo de campo de texto inválido");
        }
        return valor.getAsString();
    }

    private static long entero(JsonObject objeto, String campo) throws IOException {
        JsonElement valor = objeto.get(campo);
        if (valor == null || !valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isNumber()) {
            throw new IOException("Tipo de campo numérico inválido");
        }
        return valor.getAsLong();
    }
}

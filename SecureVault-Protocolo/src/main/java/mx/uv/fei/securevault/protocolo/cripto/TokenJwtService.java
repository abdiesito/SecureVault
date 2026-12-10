package mx.uv.fei.securevault.protocolo.cripto;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import mx.uv.fei.securevault.protocolo.dominio.TokenAcceso;

public final class TokenJwtService {

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();
    private static final String CABECERA = BASE64_URL.encodeToString(
            "{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.US_ASCII));

    private final HmacSha256 hmac;
    private final Clock reloj;

    public TokenJwtService(byte[] clave, Clock reloj) {
        this.hmac = new HmacSha256(clave);
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    public String emitir(IdUsuario usuario, RolUsuario rol, long vigenciaSegundos) throws GeneralSecurityException {
        if (vigenciaSegundos <= 0) {
            throw new IllegalArgumentException("La vigencia debe ser positiva");
        }
        long expiracion = Math.addExact(reloj.instant().getEpochSecond(), vigenciaSegundos);
        TokenAcceso token = new TokenAcceso(UUID.randomUUID(), usuario, rol, expiracion);

        JsonObject payload = new JsonObject();
        payload.addProperty("jti", token.getJti().toString());
        payload.addProperty("sub", Integer.toString(token.getSub().getValor()));
        payload.addProperty("rol", token.getRol().name());
        payload.addProperty("exp", token.getExp());
        String entrada = CABECERA + "." + BASE64_URL.encodeToString(TextoCanonico.utf8(payload.toString()));
        return entrada + "." + BASE64_URL.encodeToString(hmac.calcular(TextoCanonico.utf8(entrada)));
    }

    public TokenAcceso verificar(String compacto) throws GeneralSecurityException {
        if (compacto == null) {
            throw tokenInvalido();
        }
        String[] partes = compacto.split("\\.", 4);
        if (partes.length != 3) {
            throw tokenInvalido();
        }
        try {
            byte[] firma = decodificar(partes[2]);
            byte[] entrada = TextoCanonico.utf8(partes[0] + "." + partes[1]);
            if (!hmac.verificar(entrada, firma)) {
                throw tokenInvalido();
            }
            validarCabecera(leerObjeto(partes[0]));
            TokenAcceso token = leerClaims(leerObjeto(partes[1]));
            if (reloj.instant().getEpochSecond() >= token.getExp()) {
                throw tokenInvalido();
            }
            return token;
        } catch (IOException | IllegalStateException | IllegalArgumentException | ArithmeticException invalido) {
            throw tokenInvalido();
        }
    }

    private static void validarCabecera(Map<String, JsonPrimitive> cabecera) throws GeneralSecurityException {
        if (cabecera.size() != 2 || !"HS256".equals(texto(cabecera, "alg"))
                || !"JWT".equals(texto(cabecera, "typ"))) {
            throw tokenInvalido();
        }
    }

    private static TokenAcceso leerClaims(Map<String, JsonPrimitive> claims) throws GeneralSecurityException {
        if (claims.size() != 4 || !claims.containsKey("exp") || !claims.get("exp").isNumber()) {
            throw tokenInvalido();
        }
        String jti = texto(claims, "jti");
        UUID id = UUID.fromString(jti);
        String sub = texto(claims, "sub");
        int usuario = Integer.parseInt(sub);
        if (!id.toString().equals(jti) || !Integer.toString(usuario).equals(sub)) {
            throw tokenInvalido();
        }
        return new TokenAcceso(id, new IdUsuario(usuario), RolUsuario.valueOf(texto(claims, "rol")),
                claims.get("exp").getAsBigDecimal().longValueExact());
    }

    private static String texto(Map<String, JsonPrimitive> objeto, String campo) throws GeneralSecurityException {
        JsonPrimitive valor = objeto.get(campo);
        if (valor == null || !valor.isString()) {
            throw tokenInvalido();
        }
        return valor.getAsString();
    }

    private static Map<String, JsonPrimitive> leerObjeto(String segmento)
            throws IOException, GeneralSecurityException {
        byte[] bytes = decodificar(segmento);
        String json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        try (JsonReader lector = new JsonReader(new StringReader(json))) {
            Map<String, JsonPrimitive> campos = new HashMap<>();
            lector.beginObject();
            while (lector.hasNext()) {
                String campo = lector.nextName();
                JsonPrimitive valor = leerValor(lector);
                if (campos.put(campo, valor) != null) {
                    throw tokenInvalido();
                }
            }
            lector.endObject();
            if (lector.peek() != JsonToken.END_DOCUMENT) {
                throw tokenInvalido();
            }
            return campos;
        }
    }

    private static JsonPrimitive leerValor(JsonReader lector) throws IOException, GeneralSecurityException {
        switch (lector.peek()) {
            case STRING:
                return new JsonPrimitive(lector.nextString());
            case NUMBER:
                return new JsonPrimitive(new BigDecimal(lector.nextString()));
            default:
                throw tokenInvalido();
        }
    }

    private static byte[] decodificar(String segmento) throws GeneralSecurityException {
        byte[] bytes = Base64.getUrlDecoder().decode(segmento);
        if (bytes.length == 0 || !BASE64_URL.encodeToString(bytes).equals(segmento)) {
            throw tokenInvalido();
        }
        return bytes;
    }

    private static GeneralSecurityException tokenInvalido() {
        return new GeneralSecurityException("Token de acceso inválido");
    }
}

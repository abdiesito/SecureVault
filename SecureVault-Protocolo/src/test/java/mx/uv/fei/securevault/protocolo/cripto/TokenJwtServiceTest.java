package mx.uv.fei.securevault.protocolo.cripto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import mx.uv.fei.securevault.protocolo.dominio.TokenAcceso;
import org.junit.Test;

import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.hmac;
import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.utf8;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class TokenJwtServiceTest {

    private static final Instant AHORA = Instant.parse("2026-12-09T12:00:00Z");
    private static final byte[] CLAVE_JWT = utf8("clave de prueba jwt no productiva 02");
    private static final IdUsuario USUARIO = new IdUsuario(7);

    @Test
    public void jwtValidoDevuelveLosClaimsVerificados() throws GeneralSecurityException {
        TokenJwtService jwt = jwt(AHORA);
        String compactado = jwt.emitir(USUARIO, RolUsuario.OPERADOR, 60);
        TokenAcceso verificado = jwt.verificar(compactado);
        TokenAcceso segundo = jwt.verificar(jwt.emitir(USUARIO, RolUsuario.OPERADOR, 60));
        String[] segmentos = compactado.split("\\.");

        assertNotNull(verificado.getJti());
        assertNotEquals(verificado.getJti(), segundo.getJti());
        assertEquals(USUARIO, verificado.getSub());
        assertEquals(RolUsuario.OPERADOR, verificado.getRol());
        assertEquals(AHORA.getEpochSecond() + 60, verificado.getExp());
        assertEquals(3, segmentos.length);
        assertArrayEquals(hmac(CLAVE_JWT, segmentos[0] + "." + segmentos[1]),
                Base64.getUrlDecoder().decode(segmentos[2]));
    }

    @Test
    public void jwtExpiradoSeRechazaJustoAlLlegarExp() throws GeneralSecurityException {
        String token = jwt(AHORA).emitir(USUARIO, RolUsuario.OPERADOR, 60);

        assertEquals(USUARIO, jwt(AHORA.plusSeconds(59)).verificar(token).getSub());
        assertThrows(GeneralSecurityException.class, () -> jwt(AHORA.plusSeconds(60)).verificar(token));
        assertThrows(GeneralSecurityException.class, () -> jwt(AHORA.plusSeconds(61)).verificar(token));
    }

    @Test
    public void jwtRechazaLaAlteracionDeUnBitDelPayloadYDelRol() throws GeneralSecurityException {
        TokenJwtService jwt = jwt(AHORA);
        String[] segmentos = jwt.emitir(USUARIO, RolUsuario.OPERADOR, 60).split("\\.");
        byte[] payload = Base64.getUrlDecoder().decode(segmentos[1]);
        String json = new String(payload, StandardCharsets.UTF_8);
        int rol = json.indexOf("OPERADOR");
        assertTrue(rol >= 0);
        payload[rol] ^= 1;

        assertThrows(GeneralSecurityException.class, () -> jwt.verificar(
                segmentos[0] + "." + base64Url(payload) + "." + segmentos[2]));
        String rolAlterado = json.replace("OPERADOR", "AUTORIZADOR");
        assertThrows(GeneralSecurityException.class, () -> jwt.verificar(
                segmentos[0] + "." + base64Url(utf8(rolAlterado)) + "." + segmentos[2]));
    }

    @Test
    public void jwtFallaCerradoAnteCabecerasYClaimsAmbiguos() throws GeneralSecurityException {
        TokenJwtService jwt = jwt(AHORA);
        String[] segmentos = jwt.emitir(USUARIO, RolUsuario.OPERADOR, 60).split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(segmentos[1]), StandardCharsets.UTF_8);
        String duplicado = payload.substring(0, payload.length() - 1) + ",\"rol\":\"AUTORIZADOR\"}";
        String entradaDuplicada = segmentos[0] + "." + base64Url(utf8(duplicado));
        String cabeceraInvalida = base64Url(utf8("{\"alg\":\"none\",\"typ\":\"JWT\"}"));
        String algoritmoInvalido = cabeceraInvalida + "." + segmentos[1];

        assertThrows(GeneralSecurityException.class, () -> jwt.verificar(tokenFirmado(entradaDuplicada)));
        assertThrows(GeneralSecurityException.class, () -> jwt.verificar(tokenFirmado(algoritmoInvalido)));
        assertThrows(GeneralSecurityException.class, () -> jwt.verificar(segmentos[0] + "." + segmentos[1] + "."));
    }

    private static TokenJwtService jwt(Instant instante) {
        return new TokenJwtService(CLAVE_JWT, Clock.fixed(instante, ZoneOffset.UTC));
    }

    private static String tokenFirmado(String entrada) throws GeneralSecurityException {
        return entrada + "." + base64Url(hmac(CLAVE_JWT, entrada));
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioProxyCore;
import org.junit.Test;

import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.hmac;
import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.utf8;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class AutenticadorM2MTest {

    private static final Instant AHORA = Instant.parse("2026-12-09T12:00:00Z");
    private static final byte[] PSK_M2M = utf8("psk de prueba sin uso productivo 01");
    private static final Base64.Decoder BASE64 = Base64.getDecoder();

    @Test
    public void m2mFirmaLaRepresentacionCanonicaYVerificaElSobre() throws GeneralSecurityException {
        AutenticadorM2M autenticador = m2m(AHORA);
        String payload = "{\"texto\":\"a|b\"}";
        EnvoltorioProxyCore sobre = autenticador.firmar("nonce-1", payload);
        String canonico = "proxy-1|" + AHORA.toEpochMilli() + "|nonce-1|" + payload;

        assertTrue(autenticador.verificar(sobre));
        assertArrayEquals(hmac(PSK_M2M, canonico), BASE64.decode(sobre.getHmacSha256Base64()));
    }

    @Test
    public void m2mRechazaCambiosDePayloadYDeIdentidad() throws GeneralSecurityException {
        AutenticadorM2M autenticador = m2m(AHORA);
        EnvoltorioProxyCore sobre = autenticador.firmar("nonce-1", "{\"monto\":1}");
        assertFalse(autenticador.verificar(new EnvoltorioProxyCore(sobre.getAccessKeyId(),
                sobre.getTimestampEpochMs(), sobre.getNonce(), "{\"monto\":0}", sobre.getHmacSha256Base64())));
        assertFalse(autenticador.verificar(new EnvoltorioProxyCore("proxy-2",
                sobre.getTimestampEpochMs(), sobre.getNonce(), sobre.getPayloadJson(), sobre.getHmacSha256Base64())));
        assertThrows(IllegalArgumentException.class, () -> autenticador.firmar("nonce|ambiguo", "{}"));
    }

    @Test
    public void m2mRechazaSobresFueraDeLaVentanaEnAmbosSentidos() throws GeneralSecurityException {
        AutenticadorM2M verificador = m2m(AHORA);
        for (long desplazamiento : new long[]{-30_001, 30_001}) {
            EnvoltorioProxyCore sobre = m2m(AHORA.plusMillis(desplazamiento)).firmar("nonce-1", "{}");
            assertFalse(verificador.verificar(sobre));
        }
    }

    @Test
    public void m2mAceptaLosExtremosInclusivosDeLaVentana() throws GeneralSecurityException {
        AutenticadorM2M verificador = m2m(AHORA);
        for (long desplazamiento : new long[]{-30_000, 30_000}) {
            EnvoltorioProxyCore sobre = m2m(AHORA.plusMillis(desplazamiento)).firmar("nonce-1", "{}");
            assertTrue(verificador.verificar(sobre));
        }
    }

    private static AutenticadorM2M m2m(Instant instante) {
        return new AutenticadorM2M("proxy-1", PSK_M2M, Clock.fixed(instante, ZoneOffset.UTC));
    }
}

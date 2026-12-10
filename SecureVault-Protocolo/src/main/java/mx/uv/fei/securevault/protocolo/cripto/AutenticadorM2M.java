package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.time.Clock;
import java.util.Base64;
import java.util.Objects;

import mx.uv.fei.securevault.protocolo.red.EnvoltorioProxyCore;

public final class AutenticadorM2M {

    private static final long TOLERANCIA_MS = 30_000;

    private final String accessKeyId;
    private final HmacSha256 hmac;
    private final Clock reloj;

    public AutenticadorM2M(String accessKeyId, byte[] psk, Clock reloj) {
        TextoCanonico.validarCampo(accessKeyId, "accessKeyId");
        this.accessKeyId = accessKeyId;
        this.hmac = new HmacSha256(psk);
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    public EnvoltorioProxyCore firmar(String nonce, String payloadJson) throws GeneralSecurityException {
        long instante = reloj.millis();
        byte[] firma = hmac.calcular(canonico(instante, nonce, payloadJson));
        return new EnvoltorioProxyCore(accessKeyId, instante, nonce, payloadJson,
                Base64.getEncoder().encodeToString(firma));
    }

    public boolean verificar(EnvoltorioProxyCore sobre) throws GeneralSecurityException {
        if (sobre == null || !accessKeyId.equals(sobre.getAccessKeyId())
                || sobre.getHmacSha256Base64() == null || !esReciente(sobre.getTimestampEpochMs())) {
            return false;
        }
        try {
            byte[] mensaje = canonico(sobre.getTimestampEpochMs(), sobre.getNonce(), sobre.getPayloadJson());
            byte[] firma = Base64.getDecoder().decode(sobre.getHmacSha256Base64());
            return hmac.verificar(mensaje, firma);
        } catch (IllegalArgumentException invalido) {
            return false;
        }
    }

    private boolean esReciente(long instante) {
        try {
            long diferencia = Math.subtractExact(reloj.millis(), instante);
            return diferencia >= -TOLERANCIA_MS && diferencia <= TOLERANCIA_MS;
        } catch (ArithmeticException fueraDeRango) {
            return false;
        }
    }

    private byte[] canonico(long instante, String nonce, String payloadJson) {
        TextoCanonico.validarCampo(nonce, "nonce");
        if (payloadJson == null) {
            throw new IllegalArgumentException("Falta el payload JSON");
        }
        return TextoCanonico.utf8(accessKeyId + "|" + instante + "|" + nonce + "|" + payloadJson);
    }
}

package mx.uv.fei.securevault.protocolo.red;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EnvoltorioProxyCoreTest {

    private final Gson gson = new Gson();

    @Test
    public void envoltorioProxyCoreConservaFirmasYTimestampsDe64Bits() {
        long instante = 1796803200123L;
        EnvoltorioProxyCore original = new EnvoltorioProxyCore(
                "proxy-de-prueba", instante, "nonce-de-prueba", "{}", "TQ==");
        JsonObject json = gson.toJsonTree(original).getAsJsonObject();
        assertEquals("proxy-de-prueba", json.get("accessKeyId").getAsString());
        assertEquals(instante, json.get("timestampEpochMs").getAsLong());
        assertEquals("nonce-de-prueba", json.get("nonce").getAsString());
        assertEquals("{}", json.get("payloadJson").getAsString());
        assertEquals("TQ==", json.get("hmacSha256Base64").getAsString());

        EnvoltorioProxyCore copia = gson.fromJson(json, EnvoltorioProxyCore.class);
        assertEquals("proxy-de-prueba", copia.getAccessKeyId());
        assertEquals(instante, copia.getTimestampEpochMs());
        assertEquals("nonce-de-prueba", copia.getNonce());
        assertEquals("{}", copia.getPayloadJson());
        assertEquals("TQ==", copia.getHmacSha256Base64());
    }
}

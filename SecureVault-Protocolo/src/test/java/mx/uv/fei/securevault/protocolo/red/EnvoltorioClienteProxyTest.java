package mx.uv.fei.securevault.protocolo.red;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EnvoltorioClienteProxyTest {

    private final Gson gson = new Gson();

    @Test
    public void envoltorioClienteProxyConservaLosNombresDelContrato() {
        EnvoltorioClienteProxy original = new EnvoltorioClienteProxy("QQ==", "Qg==", "Qw==");
        JsonObject json = gson.toJsonTree(original).getAsJsonObject();
        assertEquals("QQ==", json.get("llaveAesCifradaBase64").getAsString());
        assertEquals("Qg==", json.get("ivBase64").getAsString());
        assertEquals("Qw==", json.get("payloadCifradoBase64").getAsString());

        EnvoltorioClienteProxy copia = gson.fromJson(json, EnvoltorioClienteProxy.class);
        assertEquals("QQ==", copia.getLlaveAesCifradaBase64());
        assertEquals("Qg==", copia.getIvBase64());
        assertEquals("Qw==", copia.getPayloadCifradoBase64());
    }
}

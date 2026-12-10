package mx.uv.fei.securevault.protocolo.red;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PeticionInternaTest {

    private final Gson gson = new Gson();

    @Test
    public void peticionConservaAccionTokenYPayloadJson() {
        PeticionInterna original = new PeticionInterna(
                AccionProtocolo.REGISTRAR_ORDEN, "token-de-prueba", "{\"monto\":3}");
        JsonObject json = gson.toJsonTree(original).getAsJsonObject();
        assertEquals("REGISTRAR_ORDEN", json.get("accion").getAsString());
        assertEquals("token-de-prueba", json.get("tokenAcceso").getAsString());
        assertEquals("{\"monto\":3}", json.get("payloadJson").getAsString());

        PeticionInterna copia = gson.fromJson(json, PeticionInterna.class);
        assertEquals(AccionProtocolo.REGISTRAR_ORDEN, copia.getAccion());
        assertEquals("token-de-prueba", copia.getTokenAcceso());
        assertEquals("{\"monto\":3}", copia.getPayloadJson());
    }

    @Test
    public void peticionDeInicioDeSesionAdmiteTokenAusente() {
        assertNull(new PeticionInterna(AccionProtocolo.LOGIN_MFA, null, "{}").getTokenAcceso());
    }
}

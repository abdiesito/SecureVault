package mx.uv.fei.securevault.protocolo.red;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class RespuestaServidorTest {

    private final Gson gson = new Gson();

    @Test
    public void respuestaConservaSusCuatroCampos() {
        RespuestaServidor original = new RespuestaServidor(false, 403, "Rechazada", "{}");
        JsonObject json = gson.toJsonTree(original).getAsJsonObject();
        assertFalse(json.get("exito").getAsBoolean());
        assertEquals(403, json.get("codigoEstado").getAsInt());
        assertEquals("Rechazada", json.get("mensaje").getAsString());
        assertEquals("{}", json.get("datosJson").getAsString());

        RespuestaServidor copia = gson.fromJson(json, RespuestaServidor.class);
        assertFalse(copia.isExito());
        assertEquals(403, copia.getCodigoEstado());
        assertEquals("Rechazada", copia.getMensaje());
        assertEquals("{}", copia.getDatosJson());
    }
}

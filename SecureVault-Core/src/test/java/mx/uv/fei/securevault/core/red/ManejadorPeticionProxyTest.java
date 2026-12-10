package mx.uv.fei.securevault.core.red;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.security.GeneralSecurityException;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import mx.uv.fei.securevault.core.servicio.EntornoCoreTestFixtures;
import mx.uv.fei.securevault.protocolo.cripto.CriptoHibrido;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioProxyCore;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;
import org.junit.Test;
import static org.junit.Assert.*;

public class ManejadorPeticionProxyTest {
    @Test
    public void rechazaMacInvalidoAntesDeInterpretarYRechazaNonceRepetido() throws Exception {
        EntornoCoreTestFixtures e = new EntornoCoreTestFixtures();
        assertThrows(GeneralSecurityException.class, () -> e.manejador.procesar(
                new EnvoltorioProxyCore("proxy", 59000, "n1", "texto no JSON", "AAAA")));
        char[] largo = new char[129];
        java.util.Arrays.fill(largo, 'a');
        assertThrows(GeneralSecurityException.class, () -> e.manejador.procesar(
                e.proxy.firmar(new String(largo), "{}")));
        EnvoltorioProxyCore valido = e.proxy.firmar("n1", "{\"accion\":\"LISTAR_ORDENES\"}");
        assertEquals(401, e.manejador.procesar(valido).getCodigoEstado());
        assertThrows(GeneralSecurityException.class, () -> e.manejador.procesar(valido));
    }

    @Test
    public void procesaCredencialesCifradasYEntregaUnTokenUtilizable() throws Exception {
        EntornoCoreTestFixtures e = new EntornoCoreTestFixtures();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeUTF("operador");
            String clave = "clave de prueba";
            out.writeShort(clave.length());
            out.writeChars(clave);
            out.writeChars("119246");
        }
        Gson gson = new Gson();
        JsonObject contenido = new JsonObject();
        contenido.add("credenciales", gson.toJsonTree(
                new CriptoHibrido().cifrar(bytes.toByteArray(), e.operadorLlaves.getPublic())));
        String json = gson.toJson(new PeticionInterna(AccionProtocolo.LOGIN_MFA, null, contenido.toString()));
        RespuestaServidor respuesta = e.manejador.procesar(e.proxy.firmar("login", json));
        assertEquals(200, respuesta.getCodigoEstado());
        String token = gson.fromJson(respuesta.getDatosJson(), JsonObject.class).get("tokenAcceso").getAsString();
        assertEquals(e.operador().getSub(), e.autenticacion.validarToken(token).getSub());
    }
}

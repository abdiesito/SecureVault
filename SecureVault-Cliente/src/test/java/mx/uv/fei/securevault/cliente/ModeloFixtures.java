package mx.uv.fei.securevault.cliente;

import mx.uv.fei.securevault.cliente.modelo.pojo.Sesion;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

/** Datos sintéticos para las pruebas del modelo. */
public final class ModeloFixtures {

    private ModeloFixtures() {
    }

    public static KeyPair llaves() throws GeneralSecurityException {
        return new FirmaDigitalRsa().generarLlaves();
    }

    public static String base64(byte[] datos) {
        return Base64.getEncoder().encodeToString(datos);
    }

    public static Map<String, String> entorno(KeyPair proxy, KeyPair login) {
        Map<String, String> entorno = new HashMap<>();
        entorno.put("SECUREVAULT_CLIENT_PROXY_PUBLIC_KEY", base64(proxy.getPublic().getEncoded()));
        entorno.put("SECUREVAULT_CLIENT_CORE_LOGIN_PUBLIC_KEY", base64(login.getPublic().getEncoded()));
        return entorno;
    }

    public static String token(String payloadJson) {
        return "e30." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8)) + ".firma";
    }

    public static Sesion sesion(int id, String rol) throws GeneralSecurityException {
        return Sesion.desdeToken(token("{\"sub\":\"" + id + "\",\"rol\":\"" + rol + "\"}"));
    }

    public static RespuestaServidor ok(String datosJson) {
        return new RespuestaServidor(true, 200, "Ok", datosJson);
    }

    public static RespuestaServidor fallo(int codigo) {
        return new RespuestaServidor(false, codigo, "no", null);
    }
}

package mx.uv.fei.securevault.cliente.modelo;

import java.io.IOException;
import java.security.GeneralSecurityException;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

/** Inicio y cierre de sesión. RF-01, RF-07, CU-01, CU-06. */
public final class ServicioSesion {

    private final CanalProxy.Canal canal;
    private final SobreCore sobres;

    public ServicioSesion(CanalProxy.Canal canal, SobreCore sobres) {
        this.canal = canal;
        this.sobres = sobres;
    }

    public SesionUsuario iniciar(String usuario, char[] contrasena, PinMfa pin)
            throws IOException, GeneralSecurityException {
        JsonObject payload = new JsonObject();
        payload.add("credenciales", sobres.credenciales(usuario, contrasena, pin));
        RespuestaServidor respuesta = canal.enviar(
                new PeticionInterna(AccionProtocolo.LOGIN_MFA, null, payload.toString()));
        if (respuesta.getCodigoEstado() == 401) {
            throw new CanalProxy.Rechazo(401, "Usuario, contraseña o PIN incorrectos.");
        }
        String datos = CanalProxy.datos(respuesta);
        try {
            return SesionUsuario.desdeToken(
                    JsonParser.parseString(datos).getAsJsonObject().get("tokenAcceso").getAsString());
        } catch (RuntimeException ilegible) {
            throw new IOException("El servidor no entregó una sesión.", ilegible);
        }
    }

    public void cerrar(SesionUsuario sesion) throws IOException, GeneralSecurityException {
        CanalProxy.datos(canal.enviar(
                new PeticionInterna(AccionProtocolo.REVOCAR_TOKEN, sesion.getToken(), null)));
    }
}

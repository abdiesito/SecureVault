package mx.uv.fei.securevault.cliente.modelo.servicio;

import mx.uv.fei.securevault.cliente.modelo.pojo.Sesion;
import mx.uv.fei.securevault.cliente.utilidades.CifradoCoreUtil;
import java.io.IOException;
import java.security.GeneralSecurityException;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

/** Inicio y cierre de sesión. RF-01, RF-07, CU-01, CU-06. */
public final class AutenticacionService {

    private final ComunicacionProxyService.Canal canal;
    private final CifradoCoreUtil sobres;

    public AutenticacionService(ComunicacionProxyService.Canal canal, CifradoCoreUtil sobres) {
        this.canal = canal;
        this.sobres = sobres;
    }

    public Sesion iniciar(String usuario, char[] contrasena, PinMfa pin)
            throws IOException, GeneralSecurityException {
        JsonObject payload = new JsonObject();
        payload.add("credenciales", sobres.credenciales(usuario, contrasena, pin));
        RespuestaServidor respuesta = canal.enviar(
                new PeticionInterna(AccionProtocolo.LOGIN_MFA, null, payload.toString()));
        if (respuesta.getCodigoEstado() == 401) {
            throw new ComunicacionProxyService.Rechazo(401, "Usuario, contraseña o PIN incorrectos.");
        }
        String datos = ComunicacionProxyService.datos(respuesta);
        try {
            return Sesion.desdeToken(
                    JsonParser.parseString(datos).getAsJsonObject().get("tokenAcceso").getAsString());
        } catch (RuntimeException ilegible) {
            throw new IOException("El servidor no entregó una sesión.", ilegible);
        }
    }

    public void cerrar(Sesion sesion) throws IOException, GeneralSecurityException {
        ComunicacionProxyService.datos(canal.enviar(
                new PeticionInterna(AccionProtocolo.REVOCAR_TOKEN, sesion.getToken(), null)));
    }
}

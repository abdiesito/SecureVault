package mx.uv.fei.securevault.cliente.modelo;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;

/** Identidad leída del token para elegir la pantalla; la autorización es del Core. RF-01. */
public final class SesionUsuario {

    private final IdUsuario id;
    private final RolUsuario rol;
    private final String token;

    private SesionUsuario(IdUsuario id, RolUsuario rol, String token) {
        this.id = id;
        this.rol = rol;
        this.token = token;
    }

    static SesionUsuario desdeToken(String token) throws GeneralSecurityException {
        try {
            String[] partes = token.split("\\.");
            if (partes.length != 3) {
                throw new GeneralSecurityException("Token con formato inesperado");
            }
            JsonObject datos = JsonParser.parseString(new String(
                    Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8)).getAsJsonObject();
            return new SesionUsuario(new IdUsuario(Integer.parseInt(datos.get("sub").getAsString())),
                    RolUsuario.valueOf(datos.get("rol").getAsString()), token);
        } catch (RuntimeException invalido) {
            throw new GeneralSecurityException("Token con formato inesperado", invalido);
        }
    }

    public IdUsuario getId() {
        return id;
    }

    public RolUsuario getRol() {
        return rol;
    }

    String getToken() {
        return token;
    }

    @Override
    public String toString() {
        return "SesionUsuario[" + id.getValor() + ", " + rol + "]";
    }
}

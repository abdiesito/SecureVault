package mx.uv.fei.securevault.cliente.modelo.servicio;

import mx.uv.fei.securevault.cliente.modelo.pojo.Sesion;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;

/** Consulta y verificación de la bitácora. RF-05, CU-05. */
public final class AuditoriaService {

    private final ComunicacionProxyService.Canal canal;

    public AuditoriaService(ComunicacionProxyService.Canal canal) {
        this.canal = canal;
    }

    public List<String> consultar(Sesion sesion) throws IOException, GeneralSecurityException {
        String datos = pedir(AccionProtocolo.CONSULTAR_BITACORA, sesion);
        try {
            List<String> eventos = new ArrayList<>();
            for (JsonElement elemento : JsonParser.parseString(datos).getAsJsonArray()) {
                JsonObject evento = elemento.getAsJsonObject();
                eventos.add("#" + evento.get("id_evento").getAsLong()
                        + " · " + evento.get("fecha").getAsString()
                        + " · " + (evento.has("usuarioId")
                                ? "usuario " + evento.get("usuarioId").getAsInt() : "sin usuario")
                        + " · " + evento.get("accion").getAsString()
                        + " · " + evento.get("detalle").getAsString());
            }
            return eventos;
        } catch (RuntimeException ilegible) {
            throw new IOException("El servidor entregó una bitácora ilegible.", ilegible);
        }
    }

    /** Vacío si la cadena está íntegra; si no, la primera secuencia rota. */
    public OptionalLong verificar(Sesion sesion) throws IOException, GeneralSecurityException {
        String datos = pedir(AccionProtocolo.AUDITAR_BITACORA, sesion);
        try {
            JsonObject resultado = JsonParser.parseString(datos).getAsJsonObject();
            return resultado.get("integra").getAsBoolean()
                    ? OptionalLong.empty() : OptionalLong.of(resultado.get("id_evento").getAsLong());
        } catch (RuntimeException ilegible) {
            throw new IOException("El servidor entregó una auditoría ilegible.", ilegible);
        }
    }

    private String pedir(AccionProtocolo accion, Sesion sesion)
            throws IOException, GeneralSecurityException {
        return ComunicacionProxyService.datos(canal.enviar(new PeticionInterna(accion, sesion.getToken(), null)));
    }
}

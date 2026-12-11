package mx.uv.fei.securevault.cliente.controlador;

import mx.uv.fei.securevault.cliente.modelo.pojo.Sesion;
import mx.uv.fei.securevault.cliente.modelo.servicio.AuditoriaService;
import mx.uv.fei.securevault.cliente.modelo.servicio.AutenticacionService;
import mx.uv.fei.securevault.cliente.modelo.servicio.ComunicacionProxyService;
import mx.uv.fei.securevault.cliente.modelo.servicio.OrdenService;
import mx.uv.fei.securevault.cliente.utilidades.CifradoCoreUtil;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javafx.scene.Parent;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

/** Navegador con Proxy simulado y sin hilos, para probar los controladores. */
final class EscenarioDePrueba {

    final Map<AccionProtocolo, RespuestaServidor> respuestas = new EnumMap<>(AccionProtocolo.class);
    final List<PeticionInterna> enviadas = new ArrayList<>();
    final List<String> preguntas = new ArrayList<>();
    final KeyPair llaves;
    final Navegador navegador;
    final AutenticacionService sesiones;
    Parent raiz;
    boolean confirmar = true;
    File archivo;

    EscenarioDePrueba() throws Exception {
        llaves = new FirmaDigitalRsa().generarLlaves();
        ComunicacionProxyService.Canal canal = peticion -> {
            enviadas.add(peticion);
            return respuestas.getOrDefault(peticion.getAccion(), ok(null));
        };
        CifradoCoreUtil sobres = new CifradoCoreUtil(llaves.getPublic());
        sesiones = new AutenticacionService(canal, sobres);
        navegador = new Navegador(sesiones, new OrdenService(canal, sobres), new AuditoriaService(canal),
                Runnable::run, Runnable::run, nueva -> raiz = nueva, pregunta -> {
                    preguntas.add(pregunta);
                    return confirmar;
                }, titulo -> archivo);
    }

    static RespuestaServidor ok(String datos) {
        return new RespuestaServidor(true, 200, "Ok", datos);
    }

    static RespuestaServidor fallo(int codigo) {
        return new RespuestaServidor(false, codigo, "no", null);
    }

    static RespuestaServidor token(String rol) {
        String cuerpo = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"5\",\"rol\":\"" + rol + "\"}").getBytes(StandardCharsets.UTF_8));
        return ok("{\"tokenAcceso\":\"e30." + cuerpo + ".firma\"}");
    }

    /** Abre la pantalla del rol y olvida las peticiones del inicio. */
    Sesion entrar(String rol) throws Exception {
        respuestas.put(AccionProtocolo.LOGIN_MFA, token(rol));
        Sesion sesion = sesiones.iniciar("ana", "x".toCharArray(), new PinMfa("123456".toCharArray()));
        enviadas.clear();
        navegador.abrir(sesion);
        return sesion;
    }
}

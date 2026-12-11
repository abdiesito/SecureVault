package mx.uv.fei.securevault.cliente.modelo.servicio;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.cripto.CriptoHibrido;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioClienteProxy;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

/** Único destino de red del Cliente: una solicitud cifrada por conexión con el Proxy. RF-06, RNF-01. */
public final class ComunicacionProxyService {

    private static final int MAX_TRAMA = 65_536;

    private final String host;
    private final int puerto;
    private final PublicKey proxy;
    private final Gson gson = new Gson();
    private final CriptoHibrido hibrido = new CriptoHibrido();
    private final SecureRandom aleatorio = new SecureRandom();

    public ComunicacionProxyService(String host, int puerto, PublicKey proxy) {
        if (puerto < 1 || puerto > 65_535) {
            throw new IllegalArgumentException("SECUREVAULT_CLIENT_PROXY_PORT está fuera de rango.");
        }
        this.host = host;
        this.puerto = puerto;
        this.proxy = proxy;
    }

    public static ComunicacionProxyService desdeEntorno(Map<String, String> entorno, PublicKey proxy) {
        return new ComunicacionProxyService(entorno.getOrDefault("SECUREVAULT_CLIENT_PROXY_HOST", "127.0.0.1"),
                Integer.parseInt(entorno.getOrDefault("SECUREVAULT_CLIENT_PROXY_PORT", "8443")), proxy);
    }

    public RespuestaServidor enviar(PeticionInterna peticion) throws IOException, GeneralSecurityException {
        KeyPair efimeras = new FirmaDigitalRsa().generarLlaves();
        byte[] aleatorios = new byte[32];
        aleatorio.nextBytes(aleatorios);
        String nonce = Base64.getEncoder().encodeToString(aleatorios);

        JsonObject solicitud = gson.toJsonTree(peticion).getAsJsonObject();
        solicitud.addProperty("llaveRespuestaRsaBase64",
                Base64.getEncoder().encodeToString(efimeras.getPublic().getEncoded()));
        solicitud.addProperty("nonceRespuesta", nonce);
        byte[] trama = gson.toJson(hibrido.cifrar(solicitud.toString().getBytes(StandardCharsets.UTF_8), proxy))
                .getBytes(StandardCharsets.UTF_8);
        if (trama.length > MAX_TRAMA) {
            throw new IOException("La solicitud supera el tamaño que admite el Proxy.");
        }
        return abrir(intercambiar(trama), efimeras, nonce);
    }

    private byte[] intercambiar(byte[] trama) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, puerto), 5_000);
            socket.setSoTimeout(15_000);
            DataOutputStream salida = new DataOutputStream(socket.getOutputStream());
            salida.writeInt(trama.length);
            salida.write(trama);
            salida.flush();
            DataInputStream entrada = new DataInputStream(socket.getInputStream());
            int longitud = entrada.readInt();
            if (longitud < 1 || longitud > MAX_TRAMA) {
                throw new IOException("Respuesta del Proxy fuera de tamaño.");
            }
            byte[] respuesta = new byte[longitud];
            entrada.readFully(respuesta);
            return respuesta;
        }
    }

    private RespuestaServidor abrir(byte[] trama, KeyPair efimeras, String nonce) throws GeneralSecurityException {
        try {
            EnvoltorioClienteProxy sobre = gson.fromJson(
                    new String(trama, StandardCharsets.UTF_8), EnvoltorioClienteProxy.class);
            JsonObject cuerpo = JsonParser.parseString(new String(
                    hibrido.descifrar(sobre, efimeras.getPrivate()), StandardCharsets.UTF_8)).getAsJsonObject();
            RespuestaServidor respuesta = gson.fromJson(cuerpo.get("respuesta"), RespuestaServidor.class);
            if (respuesta == null || !nonce.equals(cuerpo.get("nonceRespuesta").getAsString())) {
                throw new GeneralSecurityException("La respuesta no corresponde a la solicitud.");
            }
            return respuesta;
        } catch (RuntimeException ilegible) {
            throw new GeneralSecurityException("Respuesta ilegible del Proxy.", ilegible);
        }
    }

    /** Devuelve los datos de una respuesta aceptada o explica el rechazo. */
    static String datos(RespuestaServidor respuesta) throws Rechazo {
        if (respuesta.isExito()) {
            return respuesta.getDatosJson();
        }
        throw new Rechazo(respuesta.getCodigoEstado(), explicar(respuesta.getCodigoEstado()));
    }

    private static String explicar(int codigo) {
        switch (codigo) {
            case 400:
                return "El servidor no aceptó los datos. Revisa la captura.";
            case 401:
                return "Tu sesión terminó. Vuelve a iniciar sesión.";
            case 403:
                return "Operación denegada. Revisa el estado de la orden y usa un PIN de un periodo nuevo.";
            case 404:
                return "La orden ya no está disponible. Actualiza la lista.";
            case 502:
                return "El servidor no pudo entregar la respuesta. Avisa al equipo.";
            case 503:
                return "Servicio no disponible. Intenta de nuevo en unos segundos.";
            default:
                return "La operación falló (código " + codigo + ").";
        }
    }

    /** Envío de una petición; lo cumple {@link ComunicacionProxyService#enviar}. */
    public interface Canal {
        RespuestaServidor enviar(PeticionInterna peticion) throws IOException, GeneralSecurityException;
    }

    /** El servidor respondió que no, con un mensaje apto para la persona. */
    public static final class Rechazo extends IOException {
        private static final long serialVersionUID = 1L;
        private final int codigo;

        Rechazo(int codigo, String mensaje) {
            super(mensaje);
            this.codigo = codigo;
        }

        public int codigo() {
            return codigo;
        }
    }
}

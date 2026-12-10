package mx.uv.fei.securevault.consola;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.time.Clock;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.cripto.AutenticadorM2M;
import mx.uv.fei.securevault.protocolo.cripto.CriptoHibrido;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioClienteProxy;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioProxyCore;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

import static org.junit.Assert.assertTrue;

final class SoporteProxy {

    static final String ID = "proxy-prueba";
    static final String TOKEN = "token-sintetico-76543210";
    static final String MENSAJE = "respuesta-sintetica-1234567";
    static final Gson GSON = new Gson();
    static final KeyPair PROXY = parRsa();
    static final KeyPair CLIENTE = parRsa();
    static final String DESAFIO = base64(clave(42));

    private SoporteProxy() {
    }

    static Map<String, String> entorno() {
        Map<String, String> entorno = new HashMap<>();
        entorno.put("SECUREVAULT_PROXY_KEY_ID", ID);
        entorno.put("SECUREVAULT_PROXY_PSK", base64(clave(1)));
        entorno.put("SECUREVAULT_PROXY_RESPONSE_PSK", base64(clave(2)));
        entorno.put("SECUREVAULT_PROXY_RSA_PKCS8", base64(PROXY.getPrivate().getEncoded()));
        return entorno;
    }

    static Map<String, String> entorno(int puertoCore) {
        Map<String, String> entorno = entorno();
        entorno.put("SECUREVAULT_CORE_PORT", String.valueOf(puertoCore));
        return entorno;
    }

    static AutenticadorM2M autenticador(int direccion) {
        return new AutenticadorM2M(ID, clave(direccion), Clock.systemUTC());
    }

    static byte[] peticionCliente(String desafio) throws GeneralSecurityException {
        JsonObject solicitud = new JsonObject();
        solicitud.addProperty("accion", "REVOCAR_TOKEN");
        solicitud.addProperty("tokenAcceso", TOKEN);
        solicitud.addProperty("payloadJson", "{}");
        solicitud.addProperty("llaveRespuestaRsaBase64", base64(CLIENTE.getPublic().getEncoded()));
        solicitud.addProperty("nonceRespuesta", desafio);
        return json(new CriptoHibrido().cifrar(json(solicitud), PROXY.getPublic()));
    }

    static JsonObject abrirRespuesta(byte[] respuesta) throws GeneralSecurityException {
        EnvoltorioClienteProxy sobre = GSON.fromJson(new String(respuesta, StandardCharsets.UTF_8),
                EnvoltorioClienteProxy.class);
        return JsonParser.parseString(new String(new CriptoHibrido().descifrar(sobre, CLIENTE.getPrivate()),
                StandardCharsets.UTF_8)).getAsJsonObject();
    }

    static byte[] json(Object valor) {
        return GSON.toJson(valor).getBytes(StandardCharsets.UTF_8);
    }

    static byte[] trama(byte[] cuerpo) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream salida = new DataOutputStream(bytes)) {
            salida.writeInt(cuerpo.length);
            salida.write(cuerpo);
        }
        return bytes.toByteArray();
    }

    static byte[] leer(Socket socket) throws IOException {
        DataInputStream entrada = new DataInputStream(socket.getInputStream());
        int longitud = entrada.readInt();
        if (longitud < 1 || longitud > 262144) {
            throw new IOException("Longitud fuera del contrato");
        }
        byte[] bytes = new byte[longitud];
        entrada.readFully(bytes);
        return bytes;
    }

    static ServerSocket listener() throws IOException {
        ServerSocket servidor = new ServerSocket();
        servidor.bind(new InetSocketAddress("127.0.0.1", 0));
        servidor.setSoTimeout(4000);
        return servidor;
    }

    static Socket conectar(int puerto) throws IOException {
        Socket socket = new Socket("127.0.0.1", puerto);
        socket.setSoTimeout(4000);
        return socket;
    }

    static <T> FutureTask<T> iniciar(Callable<T> accion) {
        FutureTask<T> tarea = new FutureTask<>(accion);
        Thread hilo = new Thread(tarea, "prueba-proxy");
        hilo.setDaemon(true);
        hilo.start();
        return tarea;
    }

    static <T> T esperar(FutureTask<T> tarea) throws Exception {
        return tarea.get(6, TimeUnit.SECONDS);
    }

    static EnvoltorioProxyCore solicitudCore(Socket socket) throws IOException {
        return GSON.fromJson(new String(leer(socket), StandardCharsets.UTF_8), EnvoltorioProxyCore.class);
    }

    private static byte[] clave(int valor) {
        byte[] bytes = new byte[32];
        bytes[0] = (byte) valor;
        return bytes;
    }

    private static KeyPair parRsa() {
        try {
            return new FirmaDigitalRsa().generarLlaves();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException(error);
        }
    }

    private static String base64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    static FutureTask<EnvoltorioProxyCore> atenderCore(ServerSocket core, int clave, boolean cambiarNonce) {
        return atenderCore(core, clave, cambiarNonce, new RespuestaServidor(true, 200, MENSAJE, null));
    }

    static FutureTask<EnvoltorioProxyCore> atenderCore(ServerSocket core, int clave, boolean cambiarNonce,
            RespuestaServidor contenido) {
        return SoporteProxy.iniciar(() -> {
            try (Socket socket = core.accept()) {
                socket.setSoTimeout(4000);
                EnvoltorioProxyCore solicitud = SoporteProxy.solicitudCore(socket);
                assertTrue(SoporteProxy.autenticador(1).verificar(solicitud));
                String nonce = cambiarNonce ? "nonce-diferente" : solicitud.getNonce();
                String payload = SoporteProxy.GSON.toJson(contenido);
                EnvoltorioProxyCore respuesta = SoporteProxy.autenticador(clave).firmar(nonce, payload);
                socket.getOutputStream().write(SoporteProxy.trama(SoporteProxy.json(respuesta)));
                return solicitud;
            }
        });
    }
}

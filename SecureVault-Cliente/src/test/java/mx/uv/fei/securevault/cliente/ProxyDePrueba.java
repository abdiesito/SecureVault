package mx.uv.fei.securevault.cliente;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Base64;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.cripto.CriptoHibrido;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioClienteProxy;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

/** Atiende una solicitud en loopback con el formato de contratos-proxy-fase-4. */
public final class ProxyDePrueba implements AutoCloseable {

    private final ServerSocket escucha = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
    private final Thread hilo;
    public volatile JsonObject solicitud;
    public volatile int bytesRecibidos;

    public ProxyDePrueba(KeyPair llaves, RespuestaServidor respuesta, boolean nonceCorrecto) throws IOException {
        hilo = new Thread(() -> atender(llaves, respuesta, nonceCorrecto));
        hilo.start();
    }

    public int puerto() {
        return escucha.getLocalPort();
    }

    private void atender(KeyPair llaves, RespuestaServidor respuesta, boolean nonceCorrecto) {
        Gson gson = new Gson();
        CriptoHibrido hibrido = new CriptoHibrido();
        try (Socket cliente = escucha.accept()) {
            DataInputStream entrada = new DataInputStream(cliente.getInputStream());
            byte[] trama = new byte[entrada.readInt()];
            entrada.readFully(trama);
            bytesRecibidos = trama.length;
            solicitud = JsonParser.parseString(new String(hibrido.descifrar(gson.fromJson(
                    new String(trama, StandardCharsets.UTF_8), EnvoltorioClienteProxy.class),
                    llaves.getPrivate()), StandardCharsets.UTF_8)).getAsJsonObject();

            JsonObject cuerpo = new JsonObject();
            cuerpo.addProperty("nonceRespuesta", nonceCorrecto
                    ? solicitud.get("nonceRespuesta").getAsString() : ModeloFixtures.base64(new byte[32]));
            cuerpo.add("respuesta", gson.toJsonTree(respuesta));
            byte[] salida = gson.toJson(hibrido.cifrar(cuerpo.toString().getBytes(StandardCharsets.UTF_8),
                    new FirmaDigitalRsa().cargarPublica(Base64.getDecoder().decode(
                            solicitud.get("llaveRespuestaRsaBase64").getAsString()))))
                    .getBytes(StandardCharsets.UTF_8);
            DataOutputStream escritor = new DataOutputStream(cliente.getOutputStream());
            escritor.writeInt(salida.length);
            escritor.write(salida);
            escritor.flush();
        } catch (Exception cerrado) {
            // La prueba observa el resultado desde el lado del Cliente.
        }
    }

    @Override
    public void close() throws IOException, InterruptedException {
        escucha.close();
        hilo.join(5000);
    }
}

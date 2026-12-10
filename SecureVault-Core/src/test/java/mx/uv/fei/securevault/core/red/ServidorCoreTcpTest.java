package mx.uv.fei.securevault.core.red;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.net.Socket;
import java.util.concurrent.*;

import com.google.gson.Gson;
import mx.uv.fei.securevault.core.servicio.EntornoCoreTestFixtures;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioProxyCore;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;
import org.junit.Test;
import static org.junit.Assert.*;

public class ServidorCoreTcpTest {
    @Test
    public void tramaAcotadaRechazaLongitudFueraDeRangoYTruncamiento() throws Exception {
        byte[] trama = {0, 0, 0, 2, '{', '}'};
        assertArrayEquals("{}".getBytes(StandardCharsets.UTF_8),
                ServidorCoreTcp.leerTrama(new ByteArrayInputStream(trama)));
        assertThrows(IOException.class, () -> ServidorCoreTcp.leerTrama(
                new ByteArrayInputStream(new byte[]{0x7f, 0, 0, 0})));
        assertThrows(IOException.class, () -> ServidorCoreTcp.leerTrama(
                new ByteArrayInputStream(new byte[]{0, 0, 0, 2, 1})));
    }

    @Test
    public void cierraElSocketParaHmacInvalidoYFirmaLaRespuestaValida() throws Exception {
        EntornoCoreTestFixtures e = new EntornoCoreTestFixtures();
        ExecutorService escucha = Executors.newSingleThreadExecutor();
        try (ServidorCoreTcp servidor = new ServidorCoreTcp(0, e.manejador)) {
            Future<?> ejecucion = escucha.submit(() -> {
                servidor.servir();
                return null;
            });
            long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            int puerto;
            while ((puerto = servidor.puertoLocal()) < 0 && System.nanoTime() < limite) {
                if (ejecucion.isDone()) {
                    ejecucion.get();
                }
                Thread.sleep(10);
            }
            assertTrue(puerto > 0);
            try (Socket cliente = conectar(puerto)) {
                enviar(cliente, new EnvoltorioProxyCore("proxy", 59000, "sin-firma", "{}", "AAAA"));
                assertEquals(-1, cliente.getInputStream().read());
            }
            try (Socket cliente = conectar(puerto)) {
                enviar(cliente, e.proxy.firmar("valida", "{\"accion\":\"LISTAR_ORDENES\"}"));
                String cuerpo = new String(ServidorCoreTcp.leerTrama(cliente.getInputStream()), StandardCharsets.UTF_8);
                Gson gson = new Gson();
                EnvoltorioProxyCore sobre = gson.fromJson(cuerpo, EnvoltorioProxyCore.class);
                assertTrue(e.proxy.verificar(sobre));
                assertEquals("valida", sobre.getNonce());
                assertEquals(401, gson.fromJson(sobre.getPayloadJson(), RespuestaServidor.class).getCodigoEstado());
            }
            servidor.close();
            ejecucion.get(3, TimeUnit.SECONDS);
        } finally {
            escucha.shutdownNow();
        }
    }

    private static Socket conectar(int puerto) throws IOException {
        Socket socket = new Socket("127.0.0.1", puerto);
        socket.setSoTimeout(3000);
        return socket;
    }

    private static void enviar(Socket socket, EnvoltorioProxyCore sobre) throws IOException {
        byte[] trama = new Gson().toJson(sobre).getBytes(StandardCharsets.UTF_8);
        DataOutputStream out = new DataOutputStream(socket.getOutputStream());
        out.writeInt(trama.length);
        out.write(trama);
        out.flush();
    }
}

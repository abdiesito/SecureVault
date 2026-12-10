package mx.uv.fei.securevault.consola;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import static org.junit.Assert.*;

public class ServidorProxyTcpTest {

    @Test
    public void testTramaEnTransitoEsIlegible() throws Exception {
        try (ServerSocket core = SoporteProxy.listener();
                ServerSocket puntoCaptura = SoporteProxy.listener();
                ServidorProxyTcp proxy = new ServidorProxyTcp("127.0.0.1", 8443,
                        new PuenteProxyCore(ConfiguracionProxy.desdeEntorno(SoporteProxy.entorno(core.getLocalPort())))::reenviar)) {
            FutureTask<?> respuestaCore = SoporteProxy.atenderCore(core, 2, false);
            FutureTask<Void> escucha = escuchar(proxy);
            FutureTask<byte[][]> captura = SoporteProxy.iniciar(() -> {
                try (Socket origen = puntoCaptura.accept(); Socket destino = SoporteProxy.conectar(proxy.puertoLocal())) {
                    origen.setSoTimeout(4000);
                    byte[] ida = capturarTrama(origen);
                    destino.getOutputStream().write(ida);
                    byte[] vuelta = capturarTrama(destino);
                    origen.getOutputStream().write(vuelta);
                    return new byte[][]{ida, vuelta};
                }
            });

            try (Socket cliente = SoporteProxy.conectar(puntoCaptura.getLocalPort())) {
                cliente.getOutputStream().write(SoporteProxy.trama(SoporteProxy.peticionCliente(SoporteProxy.DESAFIO)));
                JsonObject respuesta = SoporteProxy.abrirRespuesta(SoporteProxy.leer(cliente));
                assertEquals(SoporteProxy.DESAFIO, respuesta.get("nonceRespuesta").getAsString());
                assertEquals(SoporteProxy.MENSAJE, respuesta.getAsJsonObject("respuesta").get("mensaje").getAsString());
            }
            byte[][] tramas = SoporteProxy.esperar(captura);
            comprobarCaptura(tramas[0]);
            comprobarCaptura(tramas[1]);
            SoporteProxy.esperar(respuestaCore);
            proxy.close();
            SoporteProxy.esperar(escucha);
        }
    }

    @Test
    public void rechazaLaOnceavaConexionDeLaMismaIp() throws Exception {
        AtomicInteger recibidas = new AtomicInteger();
        try (ServidorProxyTcp proxy = new ServidorProxyTcp("127.0.0.1", 0, bytes -> {
            recibidas.incrementAndGet();
            return bytes;
        })) {
            FutureTask<Void> escucha = escuchar(proxy);
            for (int i = 0; i < 10; i++) {
                try (Socket cliente = SoporteProxy.conectar(proxy.puertoLocal())) {
                    cliente.getOutputStream().write(SoporteProxy.trama(new byte[]{42}));
                    assertArrayEquals(new byte[]{42}, SoporteProxy.leer(cliente));
                }
            }
            try (Socket cliente = SoporteProxy.conectar(proxy.puertoLocal())) {
                assertEquals(-1, cliente.getInputStream().read());
            }
            assertEquals(10, recibidas.get());
            proxy.close();
            SoporteProxy.esperar(escucha);
        }
    }

    @Test
    public void cierraUnaTramaInvalidaYCedeElWorkerAlSiguienteCliente() throws Exception {
        try (ServidorProxyTcp proxy = new ServidorProxyTcp("127.0.0.1", 0, bytes -> bytes)) {
            FutureTask<Void> escucha = escuchar(proxy);
            try (Socket invalido = SoporteProxy.conectar(proxy.puertoLocal())) {
                invalido.getOutputStream().write(ByteBuffer.allocate(4).putInt(65537).array());
                assertEquals(-1, invalido.getInputStream().read());
            }
            try (Socket valido = SoporteProxy.conectar(proxy.puertoLocal())) {
                valido.getOutputStream().write(SoporteProxy.trama(new byte[]{42}));
                assertArrayEquals(new byte[]{42}, SoporteProxy.leer(valido));
            }
            proxy.close();
            SoporteProxy.esperar(escucha);
        }
    }

    @Test
    public void rechazaLaConexionCuandoLosOchoTrabajadoresEstanOcupados() throws Exception {
        CountDownLatch ocupados = new CountDownLatch(8);
        CountDownLatch continuar = new CountDownLatch(1);
        List<Socket> clientes = new ArrayList<>();
        try (ServidorProxyTcp proxy = new ServidorProxyTcp("127.0.0.1", 0, bytes -> {
            ocupados.countDown();
            try {
                if (!continuar.await(5, TimeUnit.SECONDS)) {
                    throw new IOException("La prueba no liberó a los trabajadores");
                }
                return bytes;
            } catch (InterruptedException cierre) {
                Thread.currentThread().interrupt();
                throw new IOException(cierre);
            }
        })) {
            FutureTask<Void> escucha = escuchar(proxy);
            try {
                for (int i = 0; i < 8; i++) {
                    Socket cliente = SoporteProxy.conectar(proxy.puertoLocal());
                    clientes.add(cliente);
                    cliente.getOutputStream().write(SoporteProxy.trama(new byte[]{42}));
                }
                assertTrue(ocupados.await(3, TimeUnit.SECONDS));
                try (Socket excedente = SoporteProxy.conectar(proxy.puertoLocal())) {
                    assertEquals(-1, excedente.getInputStream().read());
                }
                continuar.countDown();
                for (Socket cliente : clientes) {
                    assertArrayEquals(new byte[]{42}, SoporteProxy.leer(cliente));
                }
            } finally {
                continuar.countDown();
                for (Socket cliente : clientes) {
                    cliente.close();
                }
            }
            proxy.close();
            SoporteProxy.esperar(escucha);
        }
    }

    private static FutureTask<Void> escuchar(ServidorProxyTcp proxy) {
        return SoporteProxy.iniciar(() -> {
            proxy.servir();
            return null;
        });
    }

    private static byte[] capturarTrama(Socket socket) throws Exception {
        DataInputStream entrada = new DataInputStream(socket.getInputStream());
        byte[] cabecera = new byte[4];
        entrada.readFully(cabecera);
        int longitud = ByteBuffer.wrap(cabecera).getInt();
        assertTrue(longitud > 0 && longitud <= 65536);
        byte[] captura = new byte[4 + longitud];
        System.arraycopy(cabecera, 0, captura, 0, cabecera.length);
        entrada.readFully(captura, 4, longitud);
        return captura;
    }

    private static void comprobarCaptura(byte[] trama) {
        comprobarSinDatosSensibles(new String(trama, StandardCharsets.ISO_8859_1));
        JsonObject sobre = JsonParser.parseString(new String(trama, 4, trama.length - 4, StandardCharsets.UTF_8))
                .getAsJsonObject();
        byte[] ciphertext = Base64.getDecoder().decode(sobre.get("payloadCifradoBase64").getAsString());
        comprobarSinDatosSensibles(new String(ciphertext, StandardCharsets.ISO_8859_1));
    }

    private static void comprobarSinDatosSensibles(String datos) {
        assertFalse(datos.contains(SoporteProxy.TOKEN));
        assertFalse(datos.contains(SoporteProxy.MENSAJE));
        assertFalse(datos.contains(SoporteProxy.DESAFIO));
    }
}

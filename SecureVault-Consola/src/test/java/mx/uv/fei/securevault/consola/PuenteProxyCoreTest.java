package mx.uv.fei.securevault.consola;

import java.net.ServerSocket;
import java.net.SocketTimeoutException;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.concurrent.FutureTask;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioProxyCore;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;
import org.junit.Test;

import static org.junit.Assert.*;

public class PuenteProxyCoreTest {

    @Test
    public void firmaSoloElDtoYDevuelveLaRespuestaCifradaConElDesafio() throws Exception {
        try (ServerSocket core = SoporteProxy.listener()) {
            FutureTask<EnvoltorioProxyCore> recibida = SoporteProxy.atenderCore(core, 2, false);
            byte[] cifrada = puente(core).reenviar(SoporteProxy.peticionCliente(SoporteProxy.DESAFIO));

            EnvoltorioProxyCore reenvio = SoporteProxy.esperar(recibida);
            JsonObject dto = JsonParser.parseString(reenvio.getPayloadJson()).getAsJsonObject();
            assertEquals("REVOCAR_TOKEN", dto.get("accion").getAsString());
            assertEquals(SoporteProxy.TOKEN, dto.get("tokenAcceso").getAsString());
            assertFalse(dto.has("nonceRespuesta"));
            assertFalse(dto.has("llaveRespuestaRsaBase64"));

            JsonObject abierta = SoporteProxy.abrirRespuesta(cifrada);
            assertEquals(SoporteProxy.DESAFIO, abierta.get("nonceRespuesta").getAsString());
            assertEquals(SoporteProxy.MENSAJE, abierta.getAsJsonObject("respuesta").get("mensaje").getAsString());
        }
    }

    @Test
    public void devuelveUnErrorCifradoCuandoLaRespuestaNoCabeEnLaTramaDelCliente() throws Exception {
        try (ServerSocket core = SoporteProxy.listener()) {
            char[] datos = new char[50 * 1024];
            Arrays.fill(datos, 'x');
            String datosJson = SoporteProxy.GSON.toJson(new String(datos));
            RespuestaServidor larga = new RespuestaServidor(true, 200, SoporteProxy.MENSAJE, datosJson);
            FutureTask<EnvoltorioProxyCore> recibida = SoporteProxy.atenderCore(core, 2, false, larga);

            byte[] cifrada = puente(core).reenviar(SoporteProxy.peticionCliente(SoporteProxy.DESAFIO));
            assertTrue(cifrada.length <= 65536);
            JsonObject abierta = SoporteProxy.abrirRespuesta(cifrada);
            assertEquals(SoporteProxy.DESAFIO, abierta.get("nonceRespuesta").getAsString());
            JsonObject respuesta = abierta.getAsJsonObject("respuesta");
            assertFalse(respuesta.get("exito").getAsBoolean());
            assertEquals(502, respuesta.get("codigoEstado").getAsInt());
            assertFalse(respuesta.has("datosJson"));
            SoporteProxy.esperar(recibida);
        }
    }

    @Test
    public void rechazaUnaRespuestaAutenticadaConOtroNonce() throws Exception {
        try (ServerSocket core = SoporteProxy.listener()) {
            FutureTask<EnvoltorioProxyCore> recibida = SoporteProxy.atenderCore(core, 2, true);
            assertThrows(GeneralSecurityException.class,
                    () -> puente(core).reenviar(SoporteProxy.peticionCliente(SoporteProxy.DESAFIO)));
            SoporteProxy.esperar(recibida);
        }
    }

    @Test
    public void rechazaUnaRespuestaFirmadaConLaClaveDePeticion() throws Exception {
        try (ServerSocket core = SoporteProxy.listener()) {
            FutureTask<EnvoltorioProxyCore> recibida = SoporteProxy.atenderCore(core, 1, false);
            assertThrows(GeneralSecurityException.class,
                    () -> puente(core).reenviar(SoporteProxy.peticionCliente(SoporteProxy.DESAFIO)));
            SoporteProxy.esperar(recibida);
        }
    }

    @Test
    public void rechazaElDesafioInvalidoAntesDeContactarAlCore() throws Exception {
        try (ServerSocket core = SoporteProxy.listener()) {
            core.setSoTimeout(150);
            assertThrows(GeneralSecurityException.class, () -> puente(core).reenviar(SoporteProxy.peticionCliente("AA==")));
            assertThrows(SocketTimeoutException.class, core::accept);
        }
    }

    private static PuenteProxyCore puente(ServerSocket core) {
        return new PuenteProxyCore(ConfiguracionProxy.desdeEntorno(SoporteProxy.entorno(core.getLocalPort())));
    }
}

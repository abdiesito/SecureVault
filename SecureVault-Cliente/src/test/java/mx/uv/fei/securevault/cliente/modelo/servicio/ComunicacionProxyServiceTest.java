package mx.uv.fei.securevault.cliente.modelo.servicio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import mx.uv.fei.securevault.cliente.ModeloFixtures;
import mx.uv.fei.securevault.cliente.ProxyDePrueba;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;

import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;
import org.junit.Test;

/** RF-06, RNF-01, CU-01 a CU-06. */
public class ComunicacionProxyServiceTest {

    private static final PeticionInterna PETICION =
            new PeticionInterna(AccionProtocolo.LOGIN_MFA, null, "{\"dato\":\"sintetico\"}");

    @Test
    public void cifraLaSolicitudYAbreLaRespuestaCorrelacionada() throws Exception {
        KeyPair llaves = ModeloFixtures.llaves();
        try (ProxyDePrueba proxy = new ProxyDePrueba(llaves, ModeloFixtures.ok("{}"), true)) {
            Map<String, String> entorno = ModeloFixtures.entorno(llaves, llaves);
            entorno.put("SECUREVAULT_CLIENT_PROXY_PORT", Integer.toString(proxy.puerto()));

            RespuestaServidor respuesta = ComunicacionProxyService.desdeEntorno(entorno, llaves.getPublic()).enviar(PETICION);

            assertTrue(respuesta.isExito());
            assertEquals("LOGIN_MFA", proxy.solicitud.get("accion").getAsString());
            assertFalse(proxy.solicitud.has("tokenAcceso"));
            assertEquals(32, Base64.getDecoder()
                    .decode(proxy.solicitud.get("nonceRespuesta").getAsString()).length);
        }
    }

    @Test
    public void rechazaUnaRespuestaConOtroNonce() throws Exception {
        KeyPair llaves = ModeloFixtures.llaves();
        try (ProxyDePrueba proxy = new ProxyDePrueba(llaves, ModeloFixtures.ok("{}"), false)) {
            ComunicacionProxyService canal = new ComunicacionProxyService("127.0.0.1", proxy.puerto(), llaves.getPublic());

            assertThrows(GeneralSecurityException.class, () -> canal.enviar(PETICION));
        }
    }

    @Test
    public void rechazaPuertoInvalidoYSolicitudMayorQueLaTrama() throws Exception {
        KeyPair llaves = ModeloFixtures.llaves();
        assertThrows(IllegalArgumentException.class,
                () -> new ComunicacionProxyService("127.0.0.1", 70000, llaves.getPublic()));
        ComunicacionProxyService canal = new ComunicacionProxyService("127.0.0.1", 1, llaves.getPublic());
        PeticionInterna enorme = new PeticionInterna(AccionProtocolo.REGISTRAR_ORDEN, "t",
                String.join("", Collections.nCopies(70_000, "a")));

        assertTrue(assertThrows(IOException.class, () -> canal.enviar(enorme))
                .getMessage().contains("tamaño"));
    }

    @Test
    public void traduceElRechazoAUnMensajeQueOrienta() throws Exception {
        assertEquals("{}", ComunicacionProxyService.datos(ModeloFixtures.ok("{}")));
        for (int codigo : new int[] {400, 401, 403, 404, 502, 503, 500}) {
            ComunicacionProxyService.Rechazo rechazo = assertThrows(ComunicacionProxyService.Rechazo.class,
                    () -> ComunicacionProxyService.datos(ModeloFixtures.fallo(codigo)));
            assertEquals(codigo, rechazo.codigo());
            assertFalse(rechazo.getMessage().isEmpty());
        }
    }
}

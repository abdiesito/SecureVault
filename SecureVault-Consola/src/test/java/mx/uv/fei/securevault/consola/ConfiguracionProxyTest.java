package mx.uv.fei.securevault.consola;

import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import org.junit.Test;

import static org.junit.Assert.*;

public class ConfiguracionProxyTest {

    @Test
    public void cargaLaConfiguracionPredeterminada() throws Exception {
        ConfiguracionProxy configuracion = ConfiguracionProxy.desdeEntorno(SoporteProxy.entorno());

        assertEquals(8443, configuracion.getPuertoCliente());
        assertEquals(9443, configuracion.getPuertoCore());
        assertEquals("127.0.0.1", configuracion.getHostEscucha());
        assertArrayEquals(SoporteProxy.PROXY.getPrivate().getEncoded(), configuracion.getLlavePrivada().getEncoded());
        assertEquals(SoporteProxy.ID, configuracion.getAutenticadorPeticion().firmar("nonce", "{}").getAccessKeyId());
        assertFalse(configuracion.getAutenticadorRespuesta().verificar(
                configuracion.getAutenticadorPeticion().firmar("nonce", "{}")));
    }

    @Test
    public void cargaPuertosYDireccionConfigurados() {
        Map<String, String> entorno = SoporteProxy.entorno();
        entorno.put("SECUREVAULT_PROXY_PORT", "18443");
        entorno.put("SECUREVAULT_CORE_PORT", "19443");
        entorno.put("SECUREVAULT_PROXY_BIND_HOST", "0.0.0.0");

        ConfiguracionProxy configuracion = ConfiguracionProxy.desdeEntorno(entorno);

        assertEquals(18443, configuracion.getPuertoCliente());
        assertEquals(19443, configuracion.getPuertoCore());
        assertEquals("0.0.0.0", configuracion.getHostEscucha());
    }

    @Test
    public void rechazaPuertosFueraDelRangoTcp() {
        Map<String, String> entorno = SoporteProxy.entorno();
        entorno.put("SECUREVAULT_PROXY_PORT", "0");
        assertThrows(IllegalArgumentException.class, () -> ConfiguracionProxy.desdeEntorno(entorno));
        entorno.remove("SECUREVAULT_PROXY_PORT");
        entorno.put("SECUREVAULT_CORE_PORT", "65536");
        assertThrows(IllegalArgumentException.class, () -> ConfiguracionProxy.desdeEntorno(entorno));
    }

    @Test
    public void rechazaClavesAusentesCortasOReutilizadas() {
        Map<String, String> entorno = SoporteProxy.entorno();
        entorno.remove("SECUREVAULT_PROXY_KEY_ID");
        assertThrows(IllegalArgumentException.class, () -> ConfiguracionProxy.desdeEntorno(entorno));
        entorno.put("SECUREVAULT_PROXY_KEY_ID", SoporteProxy.ID);
        entorno.put("SECUREVAULT_PROXY_RESPONSE_PSK", Base64.getEncoder().encodeToString(new byte[31]));
        assertThrows(IllegalArgumentException.class, () -> ConfiguracionProxy.desdeEntorno(entorno));
        entorno.put("SECUREVAULT_PROXY_RESPONSE_PSK", entorno.get("SECUREVAULT_PROXY_PSK"));
        assertThrows(IllegalArgumentException.class, () -> ConfiguracionProxy.desdeEntorno(entorno));
    }

    @Test
    public void rechazaClavesConLaMismaRepresentacionEfectivaHmac() throws Exception {
        Map<String, String> entorno = SoporteProxy.entorno();
        Base64.Encoder base64 = Base64.getEncoder();
        byte[] peticion = Base64.getDecoder().decode(entorno.get("SECUREVAULT_PROXY_PSK"));
        entorno.put("SECUREVAULT_PROXY_RESPONSE_PSK", base64.encodeToString(Arrays.copyOf(peticion, 33)));

        assertThrows(IllegalArgumentException.class, () -> ConfiguracionProxy.desdeEntorno(entorno));

        byte[] larga = new byte[65];
        larga[0] = 73;
        entorno.put("SECUREVAULT_PROXY_PSK", base64.encodeToString(larga));
        entorno.put("SECUREVAULT_PROXY_RESPONSE_PSK",
                base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(larga)));

        assertThrows(IllegalArgumentException.class, () -> ConfiguracionProxy.desdeEntorno(entorno));
    }

    @Test
    public void rechazaRsaInvalidaSinExponerLaEntrada() {
        Map<String, String> entorno = SoporteProxy.entorno();
        entorno.put("SECUREVAULT_PROXY_RSA_PKCS8", Base64.getEncoder().encodeToString(new byte[32]));
        assertThrows(IllegalArgumentException.class, () -> ConfiguracionProxy.desdeEntorno(entorno));
        String invalido = "secreto-sintetico!";
        entorno.put("SECUREVAULT_PROXY_RSA_PKCS8", invalido);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ConfiguracionProxy.desdeEntorno(entorno));
        assertFalse(error.getMessage().contains(invalido));
    }
}

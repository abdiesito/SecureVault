package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.util.Arrays;

import org.junit.Test;

import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.hmac;
import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.utf8;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class HmacSha256Test {

    @Test
    public void conservaLaLlaveYVerificaSoloElMacCompletoDelMensaje() throws GeneralSecurityException {
        byte[] clave = utf8("0123456789abcdef0123456789abcdef");
        String texto = "mensaje de prueba";
        byte[] firma = hmac(clave, texto);
        HmacSha256 autenticador = new HmacSha256(clave);
        Arrays.fill(clave, (byte) 0);

        byte[] mensaje = utf8(texto);
        assertArrayEquals(firma, autenticador.calcular(mensaje));
        assertTrue(autenticador.verificar(mensaje, firma));
        assertFalse(autenticador.verificar(utf8("mensaje cambiado"), firma));
        assertFalse(autenticador.verificar(mensaje, Arrays.copyOf(firma, firma.length - 1)));
    }

    @Test
    public void rechazaLlavesAusentesOCortas() {
        assertThrows(IllegalArgumentException.class, () -> new HmacSha256(null));
        assertThrows(IllegalArgumentException.class, () -> new HmacSha256(new byte[31]));
    }
}

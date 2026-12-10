package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.KeyPair;

import javax.crypto.spec.SecretKeySpec;

import org.junit.Test;

import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.generarLlavesRsa;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class LlavesRsaTest {

    @Test
    public void reconoceLlavesRsaDe2048BitsParaFirma() throws GeneralSecurityException {
        KeyPair llaves = generarLlavesRsa(2048);

        assertEquals(2048, LlavesRsa.longitud(llaves.getPublic()));
        assertEquals(2048, LlavesRsa.longitud(llaves.getPrivate()));
        LlavesRsa.validarFirma(llaves.getPublic());
        LlavesRsa.validarFirma(llaves.getPrivate());
    }

    @Test
    public void rechazaLlavesAjenasARsaYLongitudesInsuficientesParaFirma() throws GeneralSecurityException {
        KeyPair debiles = generarLlavesRsa(1024);
        assertEquals(1024, LlavesRsa.longitud(debiles.getPublic()));
        assertThrows(InvalidKeyException.class, () -> LlavesRsa.validarFirma(debiles.getPublic()));
        assertThrows(InvalidKeyException.class, () -> LlavesRsa.longitud(new SecretKeySpec(new byte[16], "AES")));
    }
}

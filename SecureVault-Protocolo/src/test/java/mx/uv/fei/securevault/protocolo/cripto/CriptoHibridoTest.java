package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.spec.MGF1ParameterSpec;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioClienteProxy;
import org.junit.BeforeClass;
import org.junit.Test;

import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.generarLlavesRsa;
import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.utf8;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class CriptoHibridoTest {

    private static final Base64.Decoder BASE64 = Base64.getDecoder();
    private static KeyPair llaves;

    @BeforeClass
    public static void generarLlavesDePrueba() throws GeneralSecurityException {
        llaves = generarLlavesRsa(2048);
    }

    @Test
    public void cifradoHibridoRecuperaLosBytesOriginales() throws GeneralSecurityException {
        CriptoHibrido cripto = new CriptoHibrido();
        byte[] claro = utf8("Orden número 42");
        EnvoltorioClienteProxy sobre = cripto.cifrar(claro, llaves.getPublic());

        assertEquals(12, BASE64.decode(sobre.getIvBase64()).length);
        assertEquals(256, BASE64.decode(sobre.getLlaveAesCifradaBase64()).length);
        assertEquals(claro.length + 16, BASE64.decode(sobre.getPayloadCifradoBase64()).length);
        assertArrayEquals(claro, cripto.descifrar(sobre, llaves.getPrivate()));
        assertArrayEquals(new byte[0], cripto.descifrar(
                cripto.cifrar(new byte[0], llaves.getPublic()), llaves.getPrivate()));
    }

    @Test
    public void cifradoHibridoEsCompatibleConOaepSha256YGcm() throws GeneralSecurityException {
        byte[] claro = utf8("carga sintética");
        EnvoltorioClienteProxy sobre = new CriptoHibrido().cifrar(claro, llaves.getPublic());
        Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        rsa.init(Cipher.DECRYPT_MODE, llaves.getPrivate(), new OAEPParameterSpec(
                "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT));
        byte[] llaveAes = rsa.doFinal(BASE64.decode(sobre.getLlaveAesCifradaBase64()));
        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(llaveAes, "AES"),
                new GCMParameterSpec(128, BASE64.decode(sobre.getIvBase64())));

        assertArrayEquals(claro, aes.doFinal(BASE64.decode(sobre.getPayloadCifradoBase64())));
    }

    @Test
    public void cifradoHibridoRechazaUnaAlteracionDeUnBitEnElIv() throws GeneralSecurityException {
        CriptoHibrido cripto = new CriptoHibrido();
        EnvoltorioClienteProxy sobre = cripto.cifrar(utf8("orden"), llaves.getPublic());
        EnvoltorioClienteProxy alterado = new EnvoltorioClienteProxy(sobre.getLlaveAesCifradaBase64(),
                voltearBitBase64(sobre.getIvBase64()), sobre.getPayloadCifradoBase64());

        assertThrows(GeneralSecurityException.class, () -> cripto.descifrar(alterado, llaves.getPrivate()));
    }

    @Test
    public void cifradoHibridoRechazaUnaAlteracionDeUnBitEnElCifrado() throws GeneralSecurityException {
        CriptoHibrido cripto = new CriptoHibrido();
        EnvoltorioClienteProxy sobre = cripto.cifrar(utf8("orden"), llaves.getPublic());
        EnvoltorioClienteProxy alterado = new EnvoltorioClienteProxy(sobre.getLlaveAesCifradaBase64(),
                sobre.getIvBase64(), voltearBitBase64(sobre.getPayloadCifradoBase64()));

        assertThrows(GeneralSecurityException.class, () -> cripto.descifrar(alterado, llaves.getPrivate()));
    }

    @Test
    public void cifradoHibridoRechazaCamposBase64Invalidos() throws GeneralSecurityException {
        CriptoHibrido cripto = new CriptoHibrido();
        EnvoltorioClienteProxy sobre = cripto.cifrar(utf8("orden"), llaves.getPublic());
        EnvoltorioClienteProxy alterado = new EnvoltorioClienteProxy(
                sobre.getLlaveAesCifradaBase64(), "*", sobre.getPayloadCifradoBase64());

        assertThrows(GeneralSecurityException.class, () -> cripto.descifrar(alterado, llaves.getPrivate()));
    }

    private static String voltearBitBase64(String base64) {
        byte[] bytes = BASE64.decode(base64);
        bytes[0] ^= 1;
        return Base64.getEncoder().encodeToString(bytes);
    }
}

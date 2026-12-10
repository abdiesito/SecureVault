package mx.uv.fei.securevault.protocolo.cripto;

import java.math.BigDecimal;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.RSAKey;
import java.util.UUID;

import mx.uv.fei.securevault.protocolo.dominio.CuentaBeneficiario;
import mx.uv.fei.securevault.protocolo.dominio.DescripcionOrden;
import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import mx.uv.fei.securevault.protocolo.dominio.MontoOrden;
import org.junit.BeforeClass;
import org.junit.Test;

import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.generarLlavesRsa;
import static mx.uv.fei.securevault.protocolo.cripto.CriptoTestFixtures.utf8;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FirmaDigitalRsaTest {

    private static final UUID ORDEN = UUID.fromString("9d7ce8c7-20a5-4ad8-a4bf-c0b1b7c20944");
    private static final IdUsuario USUARIO = new IdUsuario(7);
    private static final CuentaBeneficiario CUENTA = new CuentaBeneficiario("000123456789012345");
    private static final DescripcionOrden DESCRIPCION = new DescripcionOrden("Pago de nómina | diciembre");
    private static final MontoOrden MONTO = new MontoOrden(new BigDecimal("25.50"));
    private static final HashSha256 DOCUMENTO = new HashSha256(
            "a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3a3");
    private static KeyPair llaves;

    @BeforeClass
    public static void generarLlavesDePrueba() throws GeneralSecurityException {
        llaves = generarLlavesRsa(2048);
    }

    @Test
    public void firmaRsaGeneraCargaYVerificaUnaOrdenCanonica() throws GeneralSecurityException {
        FirmaDigitalRsa firma = new FirmaDigitalRsa();
        KeyPair propias = firma.generarLlaves();
        assertEquals(2048, ((RSAKey) propias.getPublic()).getModulus().bitLength());
        MontoOrden monto = new MontoOrden(new BigDecimal("25.5"));
        byte[] resultado = firma.firmarOrden(ORDEN, USUARIO, CUENTA, monto, DESCRIPCION, DOCUMENTO,
                firma.cargarPrivada(propias.getPrivate().getEncoded()));
        assertTrue(firma.verificarOrden(ORDEN, USUARIO, CUENTA, MONTO, DESCRIPCION, DOCUMENTO,
                resultado, firma.cargarPublica(propias.getPublic().getEncoded())));

        Signature jca = Signature.getInstance("SHA256withRSA");
        jca.initVerify(propias.getPublic());
        jca.update(utf8("ORDEN_V1|9d7ce8c7-20a5-4ad8-a4bf-c0b1b7c20944|7|000123456789012345|25.50|"
                + DOCUMENTO.getValor() + "|Pago de nómina | diciembre"));
        assertTrue(jca.verify(resultado));
    }

    @Test
    public void firmaRsaDetectaLaAlteracionDeUnCentavo() throws GeneralSecurityException {
        FirmaDigitalRsa firma = new FirmaDigitalRsa();
        byte[] resultado = firma.firmarOrden(ORDEN, USUARIO, CUENTA, MONTO, DESCRIPCION, DOCUMENTO,
                llaves.getPrivate());

        MontoOrden alterado = new MontoOrden(new BigDecimal("25.51"));
        assertFalse(firma.verificarOrden(ORDEN, USUARIO, CUENTA, alterado, DESCRIPCION, DOCUMENTO,
                resultado, llaves.getPublic()));
    }

    @Test
    public void firmaRsaDetectaCambiosDeIdDescripcionYRespaldo() throws GeneralSecurityException {
        FirmaDigitalRsa firma = new FirmaDigitalRsa();
        byte[] resultado = firma.firmarOrden(ORDEN, USUARIO, CUENTA, MONTO, DESCRIPCION, DOCUMENTO,
                llaves.getPrivate());

        UUID otroId = UUID.fromString("9d7ce8c7-20a5-4ad8-a4bf-c0b1b7c20945");
        DescripcionOrden otroConcepto = new DescripcionOrden("Pago de nómina | noviembre");
        HashSha256 otroDocumento = new HashSha256("b" + DOCUMENTO.getValor().substring(1));
        assertFalse(firma.verificarOrden(otroId, USUARIO, CUENTA, MONTO, DESCRIPCION, DOCUMENTO,
                resultado, llaves.getPublic()));
        assertFalse(firma.verificarOrden(ORDEN, USUARIO, CUENTA, MONTO, otroConcepto, DOCUMENTO,
                resultado, llaves.getPublic()));
        assertFalse(firma.verificarOrden(ORDEN, USUARIO, CUENTA, MONTO, DESCRIPCION, otroDocumento,
                resultado, llaves.getPublic()));
    }

    @Test
    public void firmaRsaRechazaUnaFirmaDelFormatoAnterior() throws GeneralSecurityException {
        Signature jca = Signature.getInstance("SHA256withRSA");
        jca.initSign(llaves.getPrivate());
        jca.update(utf8("7|000123456789012345|25.50|" + DOCUMENTO.getValor()));
        byte[] firmaParcial = jca.sign();

        assertFalse(new FirmaDigitalRsa().verificarOrden(ORDEN, USUARIO, CUENTA, MONTO, DESCRIPCION, DOCUMENTO,
                firmaParcial, llaves.getPublic()));
    }
}

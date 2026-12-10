package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.SignatureException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Objects;
import java.util.UUID;

import mx.uv.fei.securevault.protocolo.dominio.CuentaBeneficiario;
import mx.uv.fei.securevault.protocolo.dominio.DescripcionOrden;
import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import mx.uv.fei.securevault.protocolo.dominio.MontoOrden;

public final class FirmaDigitalRsa {

    private static final String ALGORITMO = "SHA256withRSA";

    public KeyPair generarLlaves() throws GeneralSecurityException {
        KeyPairGenerator generador = KeyPairGenerator.getInstance("RSA");
        generador.initialize(LlavesRsa.BITS);
        return generador.generateKeyPair();
    }

    public PublicKey cargarPublica(byte[] der) throws GeneralSecurityException {
        PublicKey llave = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        LlavesRsa.validarFirma(llave);
        return llave;
    }

    public PrivateKey cargarPrivada(byte[] der) throws GeneralSecurityException {
        PrivateKey llave = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        LlavesRsa.validarFirma(llave);
        return llave;
    }

    public byte[] firmarOrden(UUID ordenId, IdUsuario solicitante, CuentaBeneficiario cuenta, MontoOrden monto,
            DescripcionOrden descripcion, HashSha256 hashDocumento, PrivateKey llave)
            throws GeneralSecurityException {
        LlavesRsa.validarFirma(llave);
        Signature firma = Signature.getInstance(ALGORITMO);
        firma.initSign(llave);
        firma.update(canonico(ordenId, solicitante, cuenta, monto, descripcion, hashDocumento));
        return firma.sign();
    }

    public boolean verificarOrden(UUID ordenId, IdUsuario solicitante, CuentaBeneficiario cuenta, MontoOrden monto,
            DescripcionOrden descripcion, HashSha256 hashDocumento, byte[] firmaOrden, PublicKey llave)
            throws GeneralSecurityException {
        if (firmaOrden == null) {
            return false;
        }
        LlavesRsa.validarFirma(llave);
        Signature firma = Signature.getInstance(ALGORITMO);
        firma.initVerify(llave);
        firma.update(canonico(ordenId, solicitante, cuenta, monto, descripcion, hashDocumento));
        try {
            return firma.verify(firmaOrden);
        } catch (SignatureException invalida) {
            return false;
        }
    }

    private static byte[] canonico(UUID ordenId, IdUsuario solicitante, CuentaBeneficiario cuenta, MontoOrden monto,
            DescripcionOrden descripcion, HashSha256 hashDocumento) {
        Objects.requireNonNull(ordenId, "ordenId");
        String importe = monto.getValor().setScale(2).toPlainString();
        return TextoCanonico.utf8("ORDEN_V1|" + ordenId + "|" + solicitante.getValor() + "|"
                + cuenta.getValor() + "|" + importe + "|" + hashDocumento.getValor() + "|" + descripcion.getValor());
    }
}

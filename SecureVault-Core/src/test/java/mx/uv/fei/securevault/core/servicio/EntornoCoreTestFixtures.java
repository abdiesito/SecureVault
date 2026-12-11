package mx.uv.fei.securevault.core.servicio;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Base64;
import java.util.UUID;
import javax.sql.DataSource;

import mx.uv.fei.securevault.core.persistencia.*;
import mx.uv.fei.securevault.core.red.ManejadorPeticionProxy;
import mx.uv.fei.securevault.protocolo.cripto.*;
import mx.uv.fei.securevault.protocolo.dominio.*;
import static mx.uv.fei.securevault.core.CoreFixtures.*;

public final class EntornoCoreTestFixtures {
    public final DataSource base = base();
    public final BitacoraRepositorio bitacora = new BitacoraRepositorio(base, RELOJ);
    public final CifradorRepositorios cifrador = new CifradorRepositorios(CLAVE);
    public final FirmaDigitalRsa rsa = new FirmaDigitalRsa();
    public final KeyPair operadorLlaves = rsa.generarLlaves();
    public final KeyPair autorizadorLlaves = rsa.generarLlaves();
    public final TokenJwtService jwt = new TokenJwtService(CLAVE, RELOJ);
    public final AutenticadorM2M proxy = new AutenticadorM2M("proxy", CLAVE, RELOJ);
    public final ServicioAutenticacion autenticacion;
    public final ServicioOrdenes ordenes;
    public final ServicioAuditoria auditoria;
    public final ManejadorPeticionProxy manejador;

    public EntornoCoreTestFixtures() throws Exception {
        UsuarioRepositorio usuarios = new UsuarioRepositorio();
        autenticacion = new ServicioAutenticacion(base, usuarios, new TokenRevocadoRepositorio(),
                cifrador, bitacora, jwt, RELOJ);
        ordenes = new ServicioOrdenes(new OrdenRepositorio(cifrador), usuarios, bitacora, autenticacion, rsa, RELOJ);
        auditoria = new ServicioAuditoria(bitacora);
        manejador = new ManejadorPeticionProxy(proxy, proxy, autenticacion, ordenes, auditoria,
                operadorLlaves.getPrivate(), RELOJ);
        byte[] verificador = ServicioAutenticacion.crearVerificador("clave de prueba".toCharArray());
        insertar(1, "operador", "OPERADOR", operadorLlaves.getPublic(), verificador);
        insertar(2, "autorizador", "SUPERVISOR", autorizadorLlaves.getPublic(), verificador);
        insertar(3, "auditor", "AUDITOR", operadorLlaves.getPublic(), verificador);
    }

    private void insertar(int id, String login, String rol, PublicKey llave, byte[] verificador) throws Exception {
        try (Connection c = base.getConnection(); PreparedStatement p = c.prepareStatement(
                "INSERT INTO usuarios (id, login, rol_codigo, verificador_contrasena, clave_publica_rsa, secreto_mfa_cifrado, activo, nombre, apellido_paterno, correo)"
                        + " VALUES (?, ?, ?, ?, ?, ?, TRUE, 'Nombre', 'Apellido', ?)")) {
            p.setInt(1, id);
            p.setString(2, login);
            p.setString(3, rol);
            p.setBytes(4, verificador);
            p.setBytes(5, llave.getEncoded());
            p.setBytes(6, cifrador.cifrar(CLAVE, "usuarios:" + id + ":mfa"));
            p.setString(7, login + "@example.test");
            p.executeUpdate();
        }
    }

    public TokenAcceso operador() throws Exception {
        return jwt.verificar(jwt.emitir(new IdUsuario(1), RolUsuario.OPERADOR, 300));
    }

    public TokenAcceso autorizador() throws Exception {
        return jwt.verificar(jwt.emitir(new IdUsuario(2), RolUsuario.AUTORIZADOR, 300));
    }

    public TokenAcceso auditor() throws Exception {
        return jwt.verificar(jwt.emitir(new IdUsuario(3), RolUsuario.AUDITOR, 300));
    }

    public OrdenRepositorio.Orden orden() throws Exception {
        UUID id = UUID.randomUUID();
        IdUsuario operador = new IdUsuario(1);
        CuentaBeneficiario cuenta = new CuentaBeneficiario("000123456789012345");
        MontoOrden monto = new MontoOrden(new BigDecimal("25.50"));
        DescripcionOrden descripcion = new DescripcionOrden("nómina diciembre");
        byte[] respaldo = {3, 4};
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(respaldo);
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) {
            hex.append(String.format("%02x", b & 0xff));
        }
        HashSha256 hash = new HashSha256(hex.toString());
        return new OrdenRepositorio.Orden(id, operador, cuenta, monto, descripcion, hash, respaldo,
                rsa.firmarOrden(id, operador, cuenta, monto, descripcion, hash, operadorLlaves.getPrivate()));
    }

    public byte[] firmaResolucion(OrdenRepositorio.Orden orden, boolean autorizar) throws Exception {
        Signature firma = Signature.getInstance("SHA256withRSA");
        firma.initSign(autorizadorLlaves.getPrivate());
        String datos = "RESOLUCION_V1|" + orden.id + "|" + Base64.getEncoder().encodeToString(orden.firma())
                + "|2|" + (autorizar ? "AUTORIZADA" : "RECHAZADA");
        firma.update(datos.getBytes(StandardCharsets.UTF_8));
        return firma.sign();
    }
}

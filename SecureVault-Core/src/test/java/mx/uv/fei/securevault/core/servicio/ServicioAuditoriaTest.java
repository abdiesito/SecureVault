package mx.uv.fei.securevault.core.servicio;

import java.util.OptionalLong;
import java.util.UUID;
import java.security.GeneralSecurityException;
import java.sql.Connection;
import javax.sql.DataSource;
import mx.uv.fei.securevault.core.persistencia.BitacoraRepositorio;
import mx.uv.fei.securevault.protocolo.dominio.*;
import org.junit.Test;
import static mx.uv.fei.securevault.core.CoreFixtures.*;
import static org.junit.Assert.*;

public class ServicioAuditoriaTest {
    @Test
    public void limitaVerificacionAlRolAuditor() throws Exception {
        DataSource datos = base();
        try (Connection c = datos.getConnection()) {
            ejecutar(c, "INSERT INTO usuarios (id, login, rol_codigo, verificador_contrasena, clave_publica_rsa, secreto_mfa_cifrado, activo, nombre, apellido_paterno, correo)"
                    + " VALUES (1,'auditor','AUDITOR',X'01',X'02',X'03',TRUE,'Nombre','Apellido','auditor@example.test')");
        }
        BitacoraRepositorio bitacora = new BitacoraRepositorio(datos, RELOJ);
        ServicioAuditoria auditoria = new ServicioAuditoria(bitacora);
        IdUsuario usuario = new IdUsuario(1);
        assertThrows(GeneralSecurityException.class, () -> auditoria.auditar(
                new TokenAcceso(UUID.randomUUID(), usuario, RolUsuario.OPERADOR, 600)));
        TokenAcceso token = new TokenAcceso(UUID.randomUUID(), usuario, RolUsuario.AUDITOR, 600);
        assertEquals(OptionalLong.empty(), auditoria.auditar(token));
        assertEquals("AUDITAR_BITACORA", auditoria.consultar(token).get(0).getAccion());
        assertEquals("CONSULTAR_BITACORA", bitacora.transaccion(bitacora::consultar).get(0).getAccion());
    }
}

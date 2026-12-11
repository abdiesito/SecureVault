package mx.uv.fei.securevault.core.persistencia;

import java.sql.Connection;
import java.sql.SQLException;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import org.junit.Test;
import static mx.uv.fei.securevault.core.CoreFixtures.*;
import static org.junit.Assert.*;

public class UsuarioRepositorioTest {
    @Test
    public void elEsquemaGuardaNombreApellidosYCorreoUnico() throws Exception {
        String alta = "INSERT INTO usuarios (id, login, rol_codigo, verificador_contrasena, clave_publica_rsa, "
                + "secreto_mfa_cifrado, nombre, apellido_paterno, apellido_materno, correo) VALUES ";
        try (Connection c = base().getConnection()) {
            ejecutar(c, alta + "(1,'ana','OPERADOR',X'01',X'02',X'03','Ana','Prueba',NULL,'ana@example.test')");
            assertThrows(SQLException.class, () -> ejecutar(c,
                    alta + "(2,'eva','AUDITOR',X'01',X'02',X'03','Eva','Prueba',NULL,'ana@example.test')"));
        }
    }

    @Test
    public void traduceElRolYTrataLoginComoDato() throws Exception {
        try (Connection c = base().getConnection()) {
            ejecutar(c, "INSERT INTO usuarios (id, login, rol_codigo, verificador_contrasena, clave_publica_rsa, secreto_mfa_cifrado, activo, nombre, apellido_paterno, correo)"
                    + " VALUES (1,'supervisor','SUPERVISOR',X'01',X'02',X'03',TRUE,'Nombre','Apellido','supervisor@example.test')");
            UsuarioRepositorio repositorio = new UsuarioRepositorio();
            assertEquals(RolUsuario.AUTORIZADOR, repositorio.buscarLogin(c, "supervisor").get().rol);
            assertFalse(repositorio.buscarLogin(c, "nombre'con comilla").isPresent());
        }
    }
}

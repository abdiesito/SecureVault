package mx.uv.fei.securevault.core.persistencia;

import java.sql.Connection;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import org.junit.Test;
import static mx.uv.fei.securevault.core.CoreFixtures.*;
import static org.junit.Assert.*;

public class UsuarioRepositorioTest {
    @Test
    public void traduceElRolYTrataLoginComoDato() throws Exception {
        try (Connection c = base().getConnection()) {
            ejecutar(c, "INSERT INTO usuarios VALUES (1,'supervisor','SUPERVISOR',X'01',X'02',X'03',TRUE)");
            UsuarioRepositorio repositorio = new UsuarioRepositorio();
            assertEquals(RolUsuario.AUTORIZADOR, repositorio.buscarLogin(c, "supervisor").get().rol);
            assertFalse(repositorio.buscarLogin(c, "nombre'con comilla").isPresent());
        }
    }
}

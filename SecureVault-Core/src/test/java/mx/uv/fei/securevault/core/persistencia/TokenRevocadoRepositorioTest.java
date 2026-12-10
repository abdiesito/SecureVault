package mx.uv.fei.securevault.core.persistencia;

import java.sql.Connection;
import java.util.UUID;
import mx.uv.fei.securevault.protocolo.dominio.*;
import org.junit.Test;
import static mx.uv.fei.securevault.core.CoreFixtures.*;
import static org.junit.Assert.*;

public class TokenRevocadoRepositorioTest {
    @Test
    public void revocaUnIdentificadorSinAfectarOtrosYAdmiteReintento() throws Exception {
        try (Connection c = base().getConnection()) {
            TokenRevocadoRepositorio repositorio = new TokenRevocadoRepositorio();
            TokenAcceso token = new TokenAcceso(UUID.randomUUID(), new IdUsuario(1), RolUsuario.OPERADOR, 1000);
            assertFalse(repositorio.revocado(c, token.getJti()));
            repositorio.revocar(c, token);
            repositorio.revocar(c, token);
            assertTrue(repositorio.revocado(c, token.getJti()));
            assertFalse(repositorio.revocado(c, UUID.randomUUID()));
        }
    }
}

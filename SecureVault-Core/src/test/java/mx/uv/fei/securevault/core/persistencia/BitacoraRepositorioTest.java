package mx.uv.fei.securevault.core.persistencia;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.OptionalLong;
import javax.sql.DataSource;
import org.junit.Test;
import static mx.uv.fei.securevault.core.CoreFixtures.*;
import static org.junit.Assert.*;

public class BitacoraRepositorioTest {
    @Test
    public void confirmaSecuenciasYRevierteUnEventoSiFallaLaTransaccion() throws Exception {
        DataSource bd = base();
        BitacoraRepositorio repositorio = new BitacoraRepositorio(bd, RELOJ);
        repositorio.transaccion(c -> repositorio.anexar(c, null, "LOGIN_MFA", "DENEGADA", null));
        assertThrows(SQLException.class, () -> repositorio.transaccion(c -> {
            repositorio.anexar(c, null, "LOGIN_MFA", "DENEGADA", null);
            throw new SQLException("fallo simulado");
        }));
        assertEquals(Long.valueOf(2), repositorio.transaccion(
                c -> repositorio.anexar(c, null, "LOGIN_MFA", "DENEGADA", null)));
        try (Connection c = bd.getConnection()) {
            assertEquals(OptionalLong.empty(), repositorio.auditar(c));
        }
    }
}

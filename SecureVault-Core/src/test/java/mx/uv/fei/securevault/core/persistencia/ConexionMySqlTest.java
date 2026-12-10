package mx.uv.fei.securevault.core.persistencia;

import java.util.HashMap;
import java.util.Map;
import com.mysql.cj.jdbc.MysqlDataSource;
import org.junit.Test;
import static org.junit.Assert.*;

public class ConexionMySqlTest {
    @Test
    public void defaultsLocalesYContrasenaObligatoria() throws Exception {
        Map<String, String> ajustes = new HashMap<>();
        assertThrows(IllegalArgumentException.class, () -> ConexionMySql.configurar(ajustes));
        ajustes.put("SECUREVAULT_DB_PASSWORD", "valor-de-prueba");
        MysqlDataSource fuente = ConexionMySql.configurar(ajustes);
        assertEquals("127.0.0.1", fuente.getServerName());
        assertEquals("securevault_app", fuente.getUser());
        assertEquals(3306, fuente.getPort());
        assertEquals("REQUIRED", fuente.getSslMode());
        ajustes.put("SECUREVAULT_DB_HOST", "mysql.example.test");
        assertEquals("VERIFY_IDENTITY", ConexionMySql.configurar(ajustes).getSslMode());
    }
}

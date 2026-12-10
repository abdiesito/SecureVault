package mx.uv.fei.securevault.core.persistencia;

import java.sql.SQLException;
import java.util.Map;

import com.mysql.cj.jdbc.MysqlDataSource;

public final class ConexionMySql {

    private ConexionMySql() {
    }

    public static MysqlDataSource configurar(Map<String, String> entorno) throws SQLException {
        String host = entorno.getOrDefault("SECUREVAULT_DB_HOST", "127.0.0.1");
        String nombre = entorno.getOrDefault("SECUREVAULT_DB_NAME", "securevault");
        String usuario = entorno.getOrDefault("SECUREVAULT_DB_USER", "securevault_app");
        String clave = entorno.get("SECUREVAULT_DB_PASSWORD");
        int puerto = Integer.parseInt(entorno.getOrDefault("SECUREVAULT_DB_PORT", "3306"));
        if (!host.matches("[A-Za-z0-9.-]+") || !nombre.matches("[A-Za-z0-9_]+")
                || !usuario.matches("[A-Za-z0-9_]+") || puerto < 1 || puerto > 65535
                || clave == null || clave.isEmpty()) {
            throw new IllegalArgumentException("Configuración JDBC incompleta o inválida");
        }

        MysqlDataSource datos = new MysqlDataSource();
        datos.setServerName(host);
        datos.setPort(puerto);
        datos.setDatabaseName(nombre);
        datos.setUser(usuario);
        datos.setPassword(clave);
        datos.setSslMode("127.0.0.1".equals(host) ? "REQUIRED" : "VERIFY_IDENTITY");
        datos.setServerTimezone("UTC");
        datos.setForceConnectionTimeZoneToSession(true);
        datos.setUseCursorFetch(true);
        datos.setConnectTimeout(3_000);
        datos.setSocketTimeout(10_000);
        datos.setAllowMultiQueries(false);
        datos.setAllowLoadLocalInfile(false);
        return datos;
    }
}

package mx.uv.fei.securevault.core;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import org.h2.jdbcx.JdbcDataSource;

public final class CoreFixtures {

    public static final Instant AHORA = Instant.ofEpochSecond(59);
    public static final Clock RELOJ = Clock.fixed(AHORA, ZoneOffset.UTC);
    public static final byte[] CLAVE = "12345678901234567890123456789012".getBytes(StandardCharsets.US_ASCII);
    private static final ReentrantLock BLOQUEO = new ReentrantLock();

    private CoreFixtures() {
    }

    public static JdbcDataSource base() throws Exception {
        JdbcDataSource bd = new JdbcDataSource();
        bd.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        String sql = new String(Files.readAllBytes(Paths.get("..", "database", "securevault.sql")),
                StandardCharsets.UTF_8).replaceAll("(?m)^--.*$", "");
        try (Connection c = bd.getConnection()) {
            for (String fragmento : sql.split(";")) {
                String sentencia = fragmento.trim();
                if (sentencia.startsWith("CREATE TABLE") || sentencia.startsWith("INSERT IGNORE")) {
                    ejecutar(c, sentencia.replace(" ENGINE = InnoDB", "")
                            .replace(" CHARACTER SET ascii COLLATE ascii_bin", "")
                            .replace(" UNSIGNED", ""));
                }
            }
            ejecutar(c, "CREATE ALIAS GET_LOCK FOR 'mx.uv.fei.securevault.core.CoreFixtures.tomar'");
            ejecutar(c, "CREATE ALIAS RELEASE_LOCK FOR 'mx.uv.fei.securevault.core.CoreFixtures.soltar'");
        }
        return bd;
    }

    public static int tomar(String nombre, int segundos) throws InterruptedException {
        return BLOQUEO.tryLock(segundos, TimeUnit.SECONDS) ? 1 : 0;
    }

    public static int soltar(String nombre) {
        BLOQUEO.unlock();
        return 1;
    }

    public static void ejecutar(Connection c, String consulta) throws Exception {
        try (PreparedStatement p = c.prepareStatement(consulta)) {
            p.execute();
        }
    }
}

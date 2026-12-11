package mx.uv.fei.securevault.core.persistencia;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.UUID;
import mx.uv.fei.securevault.protocolo.dominio.*;
import org.junit.Test;
import static mx.uv.fei.securevault.core.CoreFixtures.*;
import static org.junit.Assert.*;

public class OrdenRepositorioTest {
    @Test
    public void persisteCifradoYReconstruyeLosDatosOriginales() throws Exception {
        try (Connection c = base().getConnection()) {
            ejecutar(c, "INSERT INTO usuarios (id, login, rol_codigo, verificador_contrasena, clave_publica_rsa, secreto_mfa_cifrado, activo, nombre, apellido_paterno, correo)"
                    + " VALUES (1,'operador','OPERADOR',X'01',X'02',X'03',TRUE,'Nombre','Apellido','operador@example.test')");
            OrdenRepositorio repositorio = new OrdenRepositorio(new CifradorRepositorios(CLAVE));
            UUID id = UUID.randomUUID();
            OrdenRepositorio.Orden orden = new OrdenRepositorio.Orden(id, new IdUsuario(1),
                    new CuentaBeneficiario("000123456789012345"), new MontoOrden(new BigDecimal("2.50")),
                    new DescripcionOrden("concepto privado"), new HashSha256("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"), new byte[]{5}, new byte[]{1});
            repositorio.insertar(c, orden);
            try (PreparedStatement p = c.prepareStatement("SELECT datos_cifrados FROM ordenes");
                    ResultSet rs = p.executeQuery()) {
                assertTrue(rs.next());
                String dato = new String(rs.getBytes(1), StandardCharsets.ISO_8859_1);
                assertFalse(dato.contains("concepto privado"));
                assertFalse(dato.contains("000123456789012345"));
            }
            assertEquals(orden.descripcion, repositorio.buscar(c, id).get().descripcion);
        }
    }
}

package mx.uv.fei.securevault.core.persistencia;

import java.security.GeneralSecurityException;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class CifradorRepositoriosTest {
    @Test
    public void autenticaElValorYElContextoConIvIndependiente() throws Exception {
        CifradorRepositorios cifrador = new CifradorRepositorios(new byte[16]);
        byte[] valor = {1, 2, 3};
        byte[] cifrado = cifrador.cifrar(valor, "orden:1");
        assertArrayEquals(valor, cifrador.descifrar(cifrado, "orden:1"));
        assertFalse(Arrays.equals(cifrado, cifrador.cifrar(valor, "orden:1")));
        assertThrows(GeneralSecurityException.class, () -> cifrador.descifrar(cifrado, "orden:2"));
        cifrado[12] ^= 1;
        assertThrows(GeneralSecurityException.class, () -> cifrador.descifrar(cifrado, "orden:1"));
    }
}

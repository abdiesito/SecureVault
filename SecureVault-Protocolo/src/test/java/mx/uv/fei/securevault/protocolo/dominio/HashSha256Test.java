package mx.uv.fei.securevault.protocolo.dominio;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

public class HashSha256Test {

    @Test
    public void hashConservaSuRepresentacionCanonica() {
        String hex = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        assertEquals(hex, new HashSha256(hex).getValor());
        assertEquals(new HashSha256(hex), new HashSha256(hex));
        assertNotEquals(new HashSha256(hex), new HashSha256("f" + hex.substring(1)));
        for (String invalido : new String[]{null, hex.substring(1), hex + "1",
                "A" + hex.substring(1), "g" + hex.substring(1), hex.substring(1) + "\n"}) {
            assertThrows(IllegalArgumentException.class, () -> new HashSha256(invalido));
        }
    }
}

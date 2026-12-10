package mx.uv.fei.securevault.protocolo.cripto;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThrows;

public class TextoCanonicoTest {

    @Test
    public void codificaUtf8YRechazaSustitutosSinPareja() {
        assertArrayEquals(new byte[]{(byte) 0xc3, (byte) 0xa1}, TextoCanonico.utf8("á"));
        String invalido = String.valueOf(Character.MIN_HIGH_SURROGATE);
        assertThrows(IllegalArgumentException.class, () -> TextoCanonico.utf8(invalido));
    }

    @Test
    public void exigeUnCampoSinAmbiguedadConElSeparador() {
        TextoCanonico.validarCampo("proxy-1", "accessKeyId");

        for (String invalido : new String[]{null, "", "proxy|1"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> TextoCanonico.validarCampo(invalido, "accessKeyId"));
        }
    }
}

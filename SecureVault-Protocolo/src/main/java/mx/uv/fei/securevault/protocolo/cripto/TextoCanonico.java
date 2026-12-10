package mx.uv.fei.securevault.protocolo.cripto;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

final class TextoCanonico {

    private TextoCanonico() {
    }

    static void validarCampo(String valor, String campo) {
        if (valor == null || valor.isEmpty() || valor.indexOf('|') >= 0) {
            throw new IllegalArgumentException("Campo incompatible con el formato canónico: " + campo);
        }
    }

    static byte[] utf8(String texto) {
        try {
            ByteBuffer codificado = StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(texto));
            byte[] bytes = new byte[codificado.remaining()];
            codificado.get(bytes);
            return bytes;
        } catch (CharacterCodingException invalido) {
            throw new IllegalArgumentException("Texto Unicode inválido");
        }
    }
}

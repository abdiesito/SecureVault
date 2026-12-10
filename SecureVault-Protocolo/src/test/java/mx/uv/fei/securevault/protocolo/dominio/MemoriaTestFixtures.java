package mx.uv.fei.securevault.protocolo.dominio;

import java.lang.reflect.Field;

final class MemoriaTestFixtures {

    private MemoriaTestFixtures() {
    }

    static Object bufferInterno(AutoCloseable secreto) throws ReflectiveOperationException {
        // Se observa el arreglo original para detectar si se abandona sin borrarlo.
        Field campo = secreto.getClass().getDeclaredField("valor");
        campo.setAccessible(true);
        return campo.get(secreto);
    }
}

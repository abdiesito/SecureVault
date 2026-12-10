package mx.uv.fei.securevault.core;

import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class MainCoreTest {
    @Test
    public void faltaDeConfiguracionImpideCrearElServidor() {
        assertThrows(IllegalArgumentException.class, () -> MainCore.configurar(Collections.emptyMap()));
    }
}

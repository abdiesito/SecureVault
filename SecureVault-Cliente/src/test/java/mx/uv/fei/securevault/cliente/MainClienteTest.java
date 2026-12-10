package mx.uv.fei.securevault.cliente;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import javafx.application.Application;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MainClienteTest {
    @Test
    public void exponeElPuntoDeArranquePublicoDeJavaFx() throws ReflectiveOperationException {
        Application aplicacion = MainCliente.class.getConstructor().newInstance();
        assertEquals(MainCliente.class, aplicacion.getClass());

        Method entrada = MainCliente.class.getMethod("main", String[].class);
        assertTrue(Modifier.isStatic(entrada.getModifiers()));
        assertEquals(void.class, entrada.getReturnType());
    }
}

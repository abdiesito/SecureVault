package mx.uv.fei.securevault.protocolo.dominio;

import java.util.Arrays;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class DescripcionOrdenTest {

    @Test
    public void descripcionPreservaTextoNoControlEnAmbosLimites() {
        String minimo = "  abc";
        char[] largo = new char[250];
        Arrays.fill(largo, 'á');
        assertEquals(minimo, new DescripcionOrden(minimo).getValor());
        assertEquals(new DescripcionOrden(minimo), new DescripcionOrden(minimo));
        assertEquals(new String(largo), new DescripcionOrden(new String(largo)).getValor());
    }

    @Test
    public void descripcionRechazaLongitudFueraDeRangoYControles() {
        char[] largo = new char[251];
        Arrays.fill(largo, 'x');
        for (String invalido : new String[]{null, "1234", new String(largo),
                "orden\0nula", "orden\tuno", "orden\ndos", "orden" + (char) 31, "orden" + (char) 127}) {
            assertThrows(IllegalArgumentException.class, () -> new DescripcionOrden(invalido));
        }
    }
}

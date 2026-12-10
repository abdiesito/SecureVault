package mx.uv.fei.securevault.protocolo.dominio;

import java.math.BigDecimal;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

public class MontoOrdenTest {

    @Test
    public void montoAceptaLosLimitesYComparaPorValorNumerico() {
        assertEquals(new BigDecimal("0.01"), new MontoOrden(new BigDecimal("0.01")).getValor());
        assertEquals(new BigDecimal("10000000.00"),
                new MontoOrden(new BigDecimal("10000000.00")).getValor());
        MontoOrden entero = new MontoOrden(new BigDecimal("1"));
        MontoOrden decimal = new MontoOrden(new BigDecimal("1.00"));
        assertEquals(entero, decimal);
        assertEquals(entero.hashCode(), decimal.hashCode());
        assertNotEquals(entero, new MontoOrden(new BigDecimal("1.01")));
    }

    @Test
    public void montoRechazaCeroNegativosExcesoYEscalaMayorDeDos() {
        for (String invalido : new String[]{"0", "-0.01", "10000000.01", "0.001", "12.300"}) {
            assertThrows(IllegalArgumentException.class, () -> new MontoOrden(new BigDecimal(invalido)));
        }
        assertThrows(IllegalArgumentException.class, () -> new MontoOrden(null));
    }
}

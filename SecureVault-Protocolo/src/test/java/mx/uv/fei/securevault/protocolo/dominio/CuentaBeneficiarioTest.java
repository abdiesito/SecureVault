package mx.uv.fei.securevault.protocolo.dominio;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class CuentaBeneficiarioTest {

    @Test
    public void cuentaPreservaCerosIniciales() {
        String valor = "000123456789012345";
        assertEquals(valor, new CuentaBeneficiario(valor).getValor());
        assertEquals(new CuentaBeneficiario(valor), new CuentaBeneficiario(valor));
    }

    @Test
    public void cuentaExigeExactamenteDieciochoDigitosAscii() {
        for (String invalido : new String[]{null, "", "12345678901234567", "1234567890123456789",
                "12345678901234567a", "12345678901234567９", "12345678901234567\n"}) {
            assertThrows(IllegalArgumentException.class, () -> new CuentaBeneficiario(invalido));
        }
    }
}

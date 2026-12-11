package mx.uv.fei.securevault.cliente.modelo.pojo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Collections;

import com.google.gson.JsonParser;
import org.junit.Test;

/** RF-03, RNF-05, CU-02, CU-03. */
public class OrdenTest {

    private static Orden orden(String cuenta) {
        return new Orden(JsonParser.parseString("{\"id\":\"11111111-2222-3333-4444-555555555555\","
                + "\"solicitanteId\":4,\"cuentaBeneficiario\":\"" + cuenta + "\",\"monto\":10.5,"
                + "\"descripcion\":\"Pago de prueba\",\"hashDocumento\":\""
                + String.join("", Collections.nCopies(64, "a"))
                + "\",\"firma\":\"AQID\",\"estado\":\"PENDIENTE\"}").getAsJsonObject());
    }

    @Test
    public void resumeLaOrdenConDosDecimales() {
        Orden orden = orden("012345678901234567");

        assertEquals("10.50", orden.getMonto().toPlainString());
        assertEquals("Cuenta: 012345678901234567\nMonto: $10.50\nDescripción: Pago de prueba\n"
                + "Solicitante: usuario 4\nHuella del respaldo: "
                + String.join("", Collections.nCopies(64, "a")) + "\nEstado: PENDIENTE", orden.getResumen());
    }

    @Test
    public void rechazaDatosFueraDelDominio() {
        assertThrows(IllegalArgumentException.class, () -> orden("123"));
    }
}

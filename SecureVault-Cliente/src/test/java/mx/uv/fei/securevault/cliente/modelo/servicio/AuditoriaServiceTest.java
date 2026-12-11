package mx.uv.fei.securevault.cliente.modelo.servicio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import mx.uv.fei.securevault.cliente.ModeloFixtures;
import mx.uv.fei.securevault.cliente.modelo.pojo.Sesion;
import java.io.IOException;
import java.util.List;

import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import org.junit.Test;

/** RF-05, RNF-09, CU-05. */
public class AuditoriaServiceTest {

    @Test
    public void presentaLosEventos() throws Exception {
        AuditoriaService servicio = new AuditoriaService(p -> ModeloFixtures.ok(
                "[{\"id_evento\":1,\"fecha\":\"2026-12-10T00:00:00Z\",\"accion\":\"LOGIN\",\"detalle\":\"ACEPTADA\"},"
                + "{\"id_evento\":2,\"fecha\":\"2026-12-10T00:01:00Z\",\"usuarioId\":4,"
                + "\"accion\":\"X\",\"detalle\":\"d\"}]"));

        List<String> eventos = servicio.consultar(ModeloFixtures.sesion(1, "AUDITOR"));

        assertEquals("#1 · 2026-12-10T00:00:00Z · sin usuario · LOGIN · ACEPTADA", eventos.get(0));
        assertEquals("#2 · 2026-12-10T00:01:00Z · usuario 4 · X · d", eventos.get(1));
    }

    @Test
    public void informaLaPrimeraRuptura() throws Exception {
        Sesion sesion = ModeloFixtures.sesion(1, "AUDITOR");
        AuditoriaService rota = new AuditoriaService(p -> {
            assertEquals(AccionProtocolo.AUDITAR_BITACORA, p.getAccion());
            return ModeloFixtures.ok("{\"integra\":false,\"id_evento\":7}");
        });

        assertEquals(7, rota.verificar(sesion).getAsLong());
        assertFalse(new AuditoriaService(p -> ModeloFixtures.ok("{\"integra\":true}"))
                .verificar(sesion).isPresent());
        assertThrows(IOException.class,
                () -> new AuditoriaService(p -> ModeloFixtures.ok("{}")).verificar(sesion));
    }
}

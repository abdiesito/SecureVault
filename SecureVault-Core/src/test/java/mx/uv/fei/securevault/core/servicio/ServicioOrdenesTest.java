package mx.uv.fei.securevault.core.servicio;

import mx.uv.fei.securevault.core.persistencia.OrdenRepositorio;
import mx.uv.fei.securevault.protocolo.dominio.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ServicioOrdenesTest {
    @Test
    public void soloAutorizadorAjenoResuelveUnaOrdenFirmadaYRegistraEventos() throws Exception {
        EntornoCoreTestFixtures e = new EntornoCoreTestFixtures();
        OrdenRepositorio.Orden orden = e.orden();
        assertTrue(e.ordenes.registrar(e.operador(), orden));
        byte[] firma = e.firmaResolucion(orden, true);
        assertFalse(e.ordenes.resolver(e.operador(), orden.id, true, firma, new PinMfa("119246".toCharArray())));
        assertTrue(e.ordenes.resolver(e.autorizador(), orden.id, true, firma, new PinMfa("119246".toCharArray())));
        assertFalse(e.ordenes.resolver(e.autorizador(), orden.id, true, firma, new PinMfa("119246".toCharArray())));
        assertFalse(e.auditoria.auditar(e.auditor()).isPresent());
    }
}

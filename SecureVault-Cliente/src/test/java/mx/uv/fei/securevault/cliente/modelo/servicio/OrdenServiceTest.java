package mx.uv.fei.securevault.cliente.modelo.servicio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import mx.uv.fei.securevault.cliente.ModeloFixtures;
import mx.uv.fei.securevault.cliente.modelo.pojo.Orden;
import mx.uv.fei.securevault.cliente.modelo.pojo.RespaldoDocumento;
import mx.uv.fei.securevault.cliente.modelo.pojo.Sesion;
import mx.uv.fei.securevault.cliente.utilidades.CifradoCoreUtil;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.dominio.CuentaBeneficiario;
import mx.uv.fei.securevault.protocolo.dominio.DescripcionOrden;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import mx.uv.fei.securevault.protocolo.dominio.MontoOrden;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import org.junit.Test;

/** RF-02, RF-03, RF-04, RNF-08, CU-02 a CU-04. */
public class OrdenServiceTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final CuentaBeneficiario CUENTA = new CuentaBeneficiario("012345678901234567");
    private static final MontoOrden MONTO = new MontoOrden(new BigDecimal("1500.50"));
    private static final DescripcionOrden DESCRIPCION = new DescripcionOrden("Pago de prueba");
    private static final RespaldoDocumento RESPALDO = RespaldoDocumento.de(new byte[] {1, 2, 3});

    private final List<PeticionInterna> enviadas = new ArrayList<>();

    private OrdenService servicio(ComunicacionProxyService.Canal canal) throws Exception {
        return new OrdenService(peticion -> {
            enviadas.add(peticion);
            return canal.enviar(peticion);
        }, new CifradoCoreUtil(ModeloFixtures.llaves().getPublic()));
    }

    private static String vista(String monto) {
        return "{\"id\":\"" + ID + "\",\"solicitanteId\":4,\"cuentaBeneficiario\":\"012345678901234567\","
                + "\"monto\":" + monto + ",\"descripcion\":\"Pago de prueba\",\"hashDocumento\":\""
                + RESPALDO.huella().getValor() + "\",\"firma\":\"AQID\",\"estado\":\"PENDIENTE\"}";
    }

    private JsonObject cuerpo(int envio) {
        return JsonParser.parseString(enviadas.get(envio).getPayloadJson()).getAsJsonObject();
    }

    private static void registrar(OrdenService servicio, KeyPair operador) throws Exception {
        servicio.registrar(ModeloFixtures.sesion(4, "OPERADOR"), ID, CUENTA, MONTO, DESCRIPCION, RESPALDO,
                operador.getPrivate());
    }

    @Test
    public void registraUnaOrdenFirmadaPorElOperador() throws Exception {
        KeyPair operador = ModeloFixtures.llaves();

        registrar(servicio(p -> ModeloFixtures.ok(null)), operador);

        assertEquals(AccionProtocolo.REGISTRAR_ORDEN, enviadas.get(0).getAccion());
        assertTrue(new FirmaDigitalRsa().verificarOrden(ID, new IdUsuario(4), CUENTA, MONTO, DESCRIPCION,
                RESPALDO.huella(), Base64.getDecoder().decode(cuerpo(0).get("firma").getAsString()),
                operador.getPublic()));
        assertEquals(RESPALDO.base64(), cuerpo(0).get("respaldo").getAsString());
    }

    @Test
    public void unReintentoDeUnaOrdenYaRegistradaTerminaBien() throws Exception {
        registrar(servicio(p -> p.getAccion() == AccionProtocolo.REGISTRAR_ORDEN
                ? ModeloFixtures.fallo(403) : ModeloFixtures.ok(vista("1500.50"))), ModeloFixtures.llaves());

        assertEquals(2, enviadas.size());
    }

    @Test
    public void unRechazoRealSeInforma() throws Exception {
        OrdenService servicio = servicio(p -> p.getAccion() == AccionProtocolo.REGISTRAR_ORDEN
                ? ModeloFixtures.fallo(403) : ModeloFixtures.ok(vista("9.00")));
        KeyPair operador = ModeloFixtures.llaves();

        assertThrows(ComunicacionProxyService.Rechazo.class, () -> registrar(servicio, operador));
    }

    @Test
    public void listaIdentificadoresYConsultaElDetalleAparte() throws Exception {
        OrdenService servicio = servicio(p -> p.getPayloadJson() == null
                ? ModeloFixtures.ok("[\"" + ID + "\"]") : ModeloFixtures.ok(vista("1500.50")));
        Sesion sesion = ModeloFixtures.sesion(9, "AUTORIZADOR");

        assertEquals(ID, servicio.listar(sesion).get(0));
        Orden orden = servicio.consultar(sesion, ID);

        assertEquals("012345678901234567", orden.getCuenta());
        assertEquals("1500.50", orden.getMonto().toPlainString());
        assertEquals("PENDIENTE", orden.getEstado());
        assertEquals(ID.toString(), cuerpo(1).get("id").getAsString());
    }

    @Test
    public void unaRespuestaIlegibleNoSeMuestra() throws Exception {
        OrdenService servicio = servicio(p -> ModeloFixtures.ok("{\"id\":1}"));
        Sesion sesion = ModeloFixtures.sesion(9, "AUTORIZADOR");

        assertThrows(IOException.class, () -> servicio.consultar(sesion, ID));
        assertThrows(IOException.class, () -> servicio.listar(sesion));
    }

    @Test
    public void resuelveConFirmaYPinCifrado() throws Exception {
        KeyPair supervisor = ModeloFixtures.llaves();
        OrdenService servicio = servicio(p -> p.getAccion() == AccionProtocolo.LISTAR_ORDENES
                ? ModeloFixtures.ok(vista("1500.50")) : ModeloFixtures.ok(null));
        Sesion sesion = ModeloFixtures.sesion(9, "AUTORIZADOR");

        servicio.resolver(sesion, servicio.consultar(sesion, ID), false, supervisor.getPrivate(),
                new PinMfa("123456".toCharArray()));

        JsonObject envio = cuerpo(1);
        Signature verificador = Signature.getInstance("SHA256withRSA");
        verificador.initVerify(supervisor.getPublic());
        verificador.update(("RESOLUCION_V1|" + ID + "|AQID|9|RECHAZADA").getBytes(StandardCharsets.UTF_8));
        assertTrue(verificador.verify(Base64.getDecoder().decode(envio.get("firma").getAsString())));
        assertFalse(envio.get("aprobar").getAsBoolean());
        assertTrue(envio.get("pinCifrado").isJsonObject());
    }
}

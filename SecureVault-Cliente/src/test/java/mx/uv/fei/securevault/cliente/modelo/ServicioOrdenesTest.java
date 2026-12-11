package mx.uv.fei.securevault.cliente.modelo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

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
public class ServicioOrdenesTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final CuentaBeneficiario CUENTA = new CuentaBeneficiario("012345678901234567");
    private static final MontoOrden MONTO = new MontoOrden(new BigDecimal("1500.50"));
    private static final DescripcionOrden DESCRIPCION = new DescripcionOrden("Pago de prueba");
    private static final RespaldoDocumento RESPALDO = RespaldoDocumento.de(new byte[] {1, 2, 3});

    private final List<PeticionInterna> enviadas = new ArrayList<>();

    private ServicioOrdenes servicio(CanalProxy.Canal canal) throws Exception {
        return new ServicioOrdenes(peticion -> {
            enviadas.add(peticion);
            return canal.enviar(peticion);
        }, new SobreCore(ModeloFixtures.llaves().getPublic()));
    }

    private static String vista(String monto) {
        return "{\"id\":\"" + ID + "\",\"solicitanteId\":4,\"cuentaBeneficiario\":\"012345678901234567\","
                + "\"monto\":" + monto + ",\"descripcion\":\"Pago de prueba\",\"hashDocumento\":\""
                + RESPALDO.huella().getValor() + "\",\"firma\":\"AQID\",\"estado\":\"PENDIENTE\"}";
    }

    private JsonObject cuerpo(int envio) {
        return JsonParser.parseString(enviadas.get(envio).getPayloadJson()).getAsJsonObject();
    }

    private static void registrar(ServicioOrdenes servicio, KeyPair operador) throws Exception {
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
        ServicioOrdenes servicio = servicio(p -> p.getAccion() == AccionProtocolo.REGISTRAR_ORDEN
                ? ModeloFixtures.fallo(403) : ModeloFixtures.ok(vista("9.00")));
        KeyPair operador = ModeloFixtures.llaves();

        assertThrows(CanalProxy.Rechazo.class, () -> registrar(servicio, operador));
    }

    @Test
    public void listaIdentificadoresYConsultaElDetalleAparte() throws Exception {
        ServicioOrdenes servicio = servicio(p -> p.getPayloadJson() == null
                ? ModeloFixtures.ok("[\"" + ID + "\"]") : ModeloFixtures.ok(vista("1500.50")));
        SesionUsuario sesion = ModeloFixtures.sesion(9, "AUTORIZADOR");

        assertEquals(ID, servicio.listar(sesion).get(0));
        ServicioOrdenes.Orden orden = servicio.consultar(sesion, ID);

        assertEquals("012345678901234567", orden.cuenta);
        assertEquals("1500.50", orden.monto.toPlainString());
        assertEquals("PENDIENTE", orden.estado);
        assertEquals(ID.toString(), cuerpo(1).get("id").getAsString());
    }

    @Test
    public void unaRespuestaIlegibleNoSeMuestra() throws Exception {
        ServicioOrdenes servicio = servicio(p -> ModeloFixtures.ok("{\"id\":1}"));
        SesionUsuario sesion = ModeloFixtures.sesion(9, "AUTORIZADOR");

        assertThrows(IOException.class, () -> servicio.consultar(sesion, ID));
        assertThrows(IOException.class, () -> servicio.listar(sesion));
    }

    @Test
    public void resuelveConFirmaYPinCifrado() throws Exception {
        KeyPair supervisor = ModeloFixtures.llaves();
        ServicioOrdenes servicio = servicio(p -> p.getAccion() == AccionProtocolo.LISTAR_ORDENES
                ? ModeloFixtures.ok(vista("1500.50")) : ModeloFixtures.ok(null));
        SesionUsuario sesion = ModeloFixtures.sesion(9, "AUTORIZADOR");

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

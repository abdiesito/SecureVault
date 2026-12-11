package mx.uv.fei.securevault.cliente.modelo;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.dominio.CuentaBeneficiario;
import mx.uv.fei.securevault.protocolo.dominio.DescripcionOrden;
import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import mx.uv.fei.securevault.protocolo.dominio.MontoOrden;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;

/** Registro, consulta y resolución de órdenes. RF-02 a RF-04, CU-02 a CU-04. */
public final class ServicioOrdenes {

    private final CanalProxy.Canal canal;
    private final SobreCore sobres;

    public ServicioOrdenes(CanalProxy.Canal canal, SobreCore sobres) {
        this.canal = canal;
        this.sobres = sobres;
    }

    /** Repetirlo con el mismo identificador no duplica la orden. */
    public void registrar(SesionUsuario sesion, UUID id, CuentaBeneficiario cuenta, MontoOrden monto,
            DescripcionOrden descripcion, RespaldoDocumento respaldo, PrivateKey firma)
            throws IOException, GeneralSecurityException {
        JsonObject orden = new JsonObject();
        orden.addProperty("id", id.toString());
        orden.addProperty("cuentaBeneficiario", cuenta.getValor());
        orden.addProperty("monto", monto.getValor());
        orden.addProperty("descripcion", descripcion.getValor());
        orden.addProperty("hashDocumento", respaldo.huella().getValor());
        orden.addProperty("respaldo", respaldo.base64());
        orden.addProperty("firma", Base64.getEncoder().encodeToString(new FirmaDigitalRsa().firmarOrden(
                id, sesion.getId(), cuenta, monto, descripcion, respaldo.huella(), firma)));

        RespuestaServidor respuesta = enviar(AccionProtocolo.REGISTRAR_ORDEN, sesion, orden.toString());
        if (respuesta.getCodigoEstado() == 403
                && yaRegistrada(sesion, id, cuenta, monto, descripcion, respaldo.huella())) {
            return;
        }
        CanalProxy.datos(respuesta);
    }

    public List<UUID> listar(SesionUsuario sesion) throws IOException, GeneralSecurityException {
        String datos = CanalProxy.datos(enviar(AccionProtocolo.LISTAR_ORDENES, sesion, null));
        try {
            List<UUID> ordenes = new ArrayList<>();
            for (JsonElement id : JsonParser.parseString(datos).getAsJsonArray()) {
                ordenes.add(UUID.fromString(id.getAsString()));
            }
            return ordenes;
        } catch (RuntimeException ilegible) {
            throw new IOException("El servidor entregó una lista ilegible.", ilegible);
        }
    }

    public Orden consultar(SesionUsuario sesion, UUID id) throws IOException, GeneralSecurityException {
        JsonObject consulta = new JsonObject();
        consulta.addProperty("id", id.toString());
        String datos = CanalProxy.datos(enviar(AccionProtocolo.LISTAR_ORDENES, sesion, consulta.toString()));
        try {
            return new Orden(JsonParser.parseString(datos).getAsJsonObject());
        } catch (RuntimeException ilegible) {
            throw new IOException("El servidor entregó una orden ilegible.", ilegible);
        }
    }

    public void resolver(SesionUsuario sesion, Orden orden, boolean aprobar, PrivateKey firma, PinMfa pin)
            throws IOException, GeneralSecurityException {
        Signature firmante = Signature.getInstance("SHA256withRSA");
        firmante.initSign(firma);
        firmante.update(("RESOLUCION_V1|" + orden.id + "|" + orden.firma + "|" + sesion.getId().getValor()
                + "|" + (aprobar ? "AUTORIZADA" : "RECHAZADA")).getBytes(StandardCharsets.UTF_8));

        JsonObject resolucion = new JsonObject();
        resolucion.addProperty("id", orden.id.toString());
        resolucion.addProperty("aprobar", aprobar);
        resolucion.addProperty("firma", Base64.getEncoder().encodeToString(firmante.sign()));
        resolucion.add("pinCifrado", sobres.pin(pin));
        CanalProxy.datos(enviar(AccionProtocolo.RESOLVER_ORDEN, sesion, resolucion.toString()));
    }

    private boolean yaRegistrada(SesionUsuario sesion, UUID id, CuentaBeneficiario cuenta, MontoOrden monto,
            DescripcionOrden descripcion, HashSha256 huella) throws IOException, GeneralSecurityException {
        try {
            Orden previa = consultar(sesion, id);
            return previa.cuenta.equals(cuenta.getValor()) && previa.monto.compareTo(monto.getValor()) == 0
                    && previa.descripcion.equals(descripcion.getValor()) && previa.huella.equals(huella.getValor());
        } catch (CanalProxy.Rechazo noExiste) {
            return false;
        }
    }

    private RespuestaServidor enviar(AccionProtocolo accion, SesionUsuario sesion, String payload)
            throws IOException, GeneralSecurityException {
        return canal.enviar(new PeticionInterna(accion, sesion.getToken(), payload));
    }

    /** Orden validada con las primitivas del dominio. */
    public static final class Orden {
        public final UUID id;
        public final int solicitanteId;
        public final String cuenta;
        public final BigDecimal monto;
        public final String descripcion;
        public final String huella;
        public final String firma;
        public final String estado;

        private Orden(JsonObject vista) {
            id = UUID.fromString(vista.get("id").getAsString());
            solicitanteId = vista.get("solicitanteId").getAsInt();
            cuenta = new CuentaBeneficiario(vista.get("cuentaBeneficiario").getAsString()).getValor();
            monto = new MontoOrden(vista.get("monto").getAsBigDecimal()).getValor().setScale(2);
            descripcion = new DescripcionOrden(vista.get("descripcion").getAsString()).getValor();
            huella = new HashSha256(vista.get("hashDocumento").getAsString()).getValor();
            firma = vista.get("firma").getAsString();
            estado = vista.get("estado").getAsString();
        }
    }
}

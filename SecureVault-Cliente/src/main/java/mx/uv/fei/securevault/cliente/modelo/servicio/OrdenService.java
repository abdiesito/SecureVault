package mx.uv.fei.securevault.cliente.modelo.servicio;

import mx.uv.fei.securevault.cliente.modelo.pojo.Orden;
import mx.uv.fei.securevault.cliente.modelo.pojo.Orden;
import mx.uv.fei.securevault.cliente.modelo.pojo.RespaldoDocumento;
import mx.uv.fei.securevault.cliente.modelo.pojo.Sesion;
import mx.uv.fei.securevault.cliente.utilidades.CifradoCoreUtil;
import java.io.IOException;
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
public final class OrdenService {

    private final ComunicacionProxyService.Canal canal;
    private final CifradoCoreUtil sobres;

    public OrdenService(ComunicacionProxyService.Canal canal, CifradoCoreUtil sobres) {
        this.canal = canal;
        this.sobres = sobres;
    }

    /** Repetirlo con el mismo identificador no duplica la orden. */
    public void registrar(Sesion sesion, UUID id, CuentaBeneficiario cuenta, MontoOrden monto,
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
        ComunicacionProxyService.datos(respuesta);
    }

    public List<UUID> listar(Sesion sesion) throws IOException, GeneralSecurityException {
        String datos = ComunicacionProxyService.datos(enviar(AccionProtocolo.LISTAR_ORDENES, sesion, null));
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

    public Orden consultar(Sesion sesion, UUID id) throws IOException, GeneralSecurityException {
        JsonObject consulta = new JsonObject();
        consulta.addProperty("id", id.toString());
        String datos = ComunicacionProxyService.datos(enviar(AccionProtocolo.LISTAR_ORDENES, sesion, consulta.toString()));
        try {
            return new Orden(JsonParser.parseString(datos).getAsJsonObject());
        } catch (RuntimeException ilegible) {
            throw new IOException("El servidor entregó una orden ilegible.", ilegible);
        }
    }

    public void resolver(Sesion sesion, Orden orden, boolean aprobar, PrivateKey firma, PinMfa pin)
            throws IOException, GeneralSecurityException {
        Signature firmante = Signature.getInstance("SHA256withRSA");
        firmante.initSign(firma);
        firmante.update(("RESOLUCION_V1|" + orden.getId() + "|" + orden.getFirma() + "|" + sesion.getId().getValor()
                + "|" + (aprobar ? "AUTORIZADA" : "RECHAZADA")).getBytes(StandardCharsets.UTF_8));

        JsonObject resolucion = new JsonObject();
        resolucion.addProperty("id", orden.getId().toString());
        resolucion.addProperty("aprobar", aprobar);
        resolucion.addProperty("firma", Base64.getEncoder().encodeToString(firmante.sign()));
        resolucion.add("pinCifrado", sobres.pin(pin));
        ComunicacionProxyService.datos(enviar(AccionProtocolo.RESOLVER_ORDEN, sesion, resolucion.toString()));
    }

    private boolean yaRegistrada(Sesion sesion, UUID id, CuentaBeneficiario cuenta, MontoOrden monto,
            DescripcionOrden descripcion, HashSha256 huella) throws IOException, GeneralSecurityException {
        try {
            Orden previa = consultar(sesion, id);
            return previa.getCuenta().equals(cuenta.getValor()) && previa.getMonto().compareTo(monto.getValor()) == 0
                    && previa.getDescripcion().equals(descripcion.getValor()) && previa.getHuella().equals(huella.getValor());
        } catch (ComunicacionProxyService.Rechazo noExiste) {
            return false;
        }
    }

    private RespuestaServidor enviar(AccionProtocolo accion, Sesion sesion, String payload)
            throws IOException, GeneralSecurityException {
        return canal.enviar(new PeticionInterna(accion, sesion.getToken(), payload));
    }
}

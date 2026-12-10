package mx.uv.fei.securevault.protocolo.red;

public final class PeticionInterna {

    private final AccionProtocolo accion;
    private final String tokenAcceso;
    private final String payloadJson;

    public PeticionInterna(AccionProtocolo accion, String tokenAcceso, String payloadJson) {
        this.accion = accion;
        this.tokenAcceso = tokenAcceso;
        this.payloadJson = payloadJson;
    }

    public AccionProtocolo getAccion() {
        return accion;
    }

    public String getTokenAcceso() {
        return tokenAcceso;
    }

    public String getPayloadJson() {
        return payloadJson;
    }
}

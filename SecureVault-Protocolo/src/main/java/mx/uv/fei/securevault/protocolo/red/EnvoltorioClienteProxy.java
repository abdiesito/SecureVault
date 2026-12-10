package mx.uv.fei.securevault.protocolo.red;

public final class EnvoltorioClienteProxy {

    private final String llaveAesCifradaBase64;
    private final String ivBase64;
    private final String payloadCifradoBase64;

    public EnvoltorioClienteProxy(String llaveAesCifradaBase64, String ivBase64, String payloadCifradoBase64) {
        this.llaveAesCifradaBase64 = llaveAesCifradaBase64;
        this.ivBase64 = ivBase64;
        this.payloadCifradoBase64 = payloadCifradoBase64;
    }

    public String getLlaveAesCifradaBase64() {
        return llaveAesCifradaBase64;
    }

    public String getIvBase64() {
        return ivBase64;
    }

    public String getPayloadCifradoBase64() {
        return payloadCifradoBase64;
    }
}

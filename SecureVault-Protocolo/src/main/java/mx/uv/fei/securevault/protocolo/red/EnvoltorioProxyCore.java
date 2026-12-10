package mx.uv.fei.securevault.protocolo.red;

public final class EnvoltorioProxyCore {

    private final String accessKeyId;
    private final long timestampEpochMs;
    private final String nonce;
    private final String payloadJson;
    private final String hmacSha256Base64;

    public EnvoltorioProxyCore(String accessKeyId, long timestampEpochMs, String nonce,
            String payloadJson, String hmacSha256Base64) {
        this.accessKeyId = accessKeyId;
        this.timestampEpochMs = timestampEpochMs;
        this.nonce = nonce;
        this.payloadJson = payloadJson;
        this.hmacSha256Base64 = hmacSha256Base64;
    }

    public String getAccessKeyId() {
        return accessKeyId;
    }

    public long getTimestampEpochMs() {
        return timestampEpochMs;
    }

    public String getNonce() {
        return nonce;
    }

    public String getPayloadJson() {
        return payloadJson;
    }

    public String getHmacSha256Base64() {
        return hmacSha256Base64;
    }
}

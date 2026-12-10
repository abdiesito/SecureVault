package mx.uv.fei.securevault.protocolo.red;

public final class RespuestaServidor {

    private final boolean exito;
    private final int codigoEstado;
    private final String mensaje;
    private final String datosJson;

    public RespuestaServidor(boolean exito, int codigoEstado, String mensaje, String datosJson) {
        this.exito = exito;
        this.codigoEstado = codigoEstado;
        this.mensaje = mensaje;
        this.datosJson = datosJson;
    }

    public boolean isExito() {
        return exito;
    }

    public int getCodigoEstado() {
        return codigoEstado;
    }

    public String getMensaje() {
        return mensaje;
    }

    public String getDatosJson() {
        return datosJson;
    }
}

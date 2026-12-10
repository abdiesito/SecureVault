package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;

import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;

public final class EncadenadorBitacora {

    public static final HashSha256 GENESIS = new HashSha256(
            "0000000000000000000000000000000000000000000000000000000000000000");
    private static final String HEX = "0123456789abcdef";

    public RegistroBitacora crear(long id, Instant fecha, IdUsuario usuarioId, String accion, String detalle,
            HashSha256 hashAnterior) throws GeneralSecurityException {
        Objects.requireNonNull(fecha, "fecha");
        Objects.requireNonNull(detalle, "detalle");
        HashSha256 hash = calcular(id, fecha, usuarioId, accion, detalle, hashAnterior);
        return new RegistroBitacora(id, fecha, usuarioId, accion, detalle, hashAnterior, hash);
    }

    public OptionalLong verificarCadena(List<RegistroBitacora> registros) throws GeneralSecurityException {
        long esperado = 1;
        HashSha256 anterior = GENESIS;
        for (RegistroBitacora registro : registros) {
            if (registro == null) {
                return OptionalLong.of(esperado);
            }
            if (registro.getId() != esperado || !anterior.equals(registro.getHashAnterior())
                    || !huellaIntegra(registro)) {
                return OptionalLong.of(registro.getId());
            }
            anterior = registro.getHash();
            esperado++;
        }
        return OptionalLong.empty();
    }

    private static boolean huellaIntegra(RegistroBitacora registro) throws GeneralSecurityException {
        try {
            return registro.getHash().equals(calcular(registro.getId(), registro.getFecha(),
                    registro.getUsuarioId(), registro.getAccion(), registro.getDetalle(), registro.getHashAnterior()));
        } catch (IllegalArgumentException textoInvalido) {
            return false;
        }
    }

    private static HashSha256 calcular(long id, Instant fecha, IdUsuario usuarioId, String accion, String detalle,
            HashSha256 hashAnterior) throws GeneralSecurityException {
        String usuario = usuarioId == null ? "" : Integer.toString(usuarioId.getValor());
        String texto = id + "|" + fecha + "|" + usuario + "|" + accion + "|" + detalle + "|" + hashAnterior.getValor();
        byte[] huella = MessageDigest.getInstance("SHA-256").digest(TextoCanonico.utf8(texto));
        StringBuilder hexadecimal = new StringBuilder(huella.length * 2);
        for (byte valor : huella) {
            hexadecimal.append(HEX.charAt((valor & 0xff) >>> 4));
            hexadecimal.append(HEX.charAt(valor & 0xf));
        }
        return new HashSha256(hexadecimal.toString());
    }
}

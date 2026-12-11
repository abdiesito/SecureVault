package mx.uv.fei.securevault.cliente.utilidades;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.util.Arrays;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import mx.uv.fei.securevault.protocolo.cripto.CriptoHibrido;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;

/** Secretos cifrados para que solo el Core los lea. RNF-01, RNF-06, CU-01, CU-04. */
public final class CifradoCoreUtil {

    private static final Pattern USUARIO = Pattern.compile("[A-Za-z0-9_.-]{1,64}");

    private final PublicKey core;

    public CifradoCoreUtil(PublicKey core) {
        this.core = core;
    }

    public static boolean usuarioValido(String usuario) {
        return usuario != null && USUARIO.matcher(usuario).matches();
    }

    /** Consume el PIN y borra la contraseña, también cuando algo falla. */
    public JsonObject credenciales(String usuario, char[] contrasena, PinMfa pin) throws GeneralSecurityException {
        char[] digitos = null;
        try {
            if (!usuarioValido(usuario) || contrasena.length == 0 || contrasena.length > 128) {
                throw new IllegalArgumentException("Usuario o contraseña con formato inválido");
            }
            digitos = pin.consumir();
            byte[] nombre = usuario.getBytes(StandardCharsets.US_ASCII);
            ByteBuffer claro = ByteBuffer.allocate(
                    4 + nombre.length + (contrasena.length + digitos.length) * 2);
            claro.putShort((short) nombre.length).put(nombre).putShort((short) contrasena.length);
            escribir(claro, contrasena);
            escribir(claro, digitos);
            return cifrar(claro.array());
        } finally {
            Arrays.fill(contrasena, '\0');
            if (digitos != null) {
                Arrays.fill(digitos, '\0');
            }
        }
    }

    public JsonObject pin(PinMfa pin) throws GeneralSecurityException {
        char[] digitos = pin.consumir();
        try {
            ByteBuffer claro = ByteBuffer.allocate(digitos.length * 2);
            escribir(claro, digitos);
            return cifrar(claro.array());
        } finally {
            Arrays.fill(digitos, '\0');
        }
    }

    private static void escribir(ByteBuffer destino, char[] texto) {
        for (char caracter : texto) {
            destino.putChar(caracter);
        }
    }

    private JsonObject cifrar(byte[] claro) throws GeneralSecurityException {
        try {
            return new Gson().toJsonTree(new CriptoHibrido().cifrar(claro, core)).getAsJsonObject();
        } finally {
            Arrays.fill(claro, (byte) 0);
        }
    }
}

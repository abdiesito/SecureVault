package mx.uv.fei.securevault.cliente.utilidades;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import mx.uv.fei.securevault.cliente.ModeloFixtures;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.security.KeyPair;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import mx.uv.fei.securevault.protocolo.cripto.CriptoHibrido;
import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.red.EnvoltorioClienteProxy;
import org.junit.Test;

/** RNF-01, RNF-06, CU-01, CU-04. Se lee igual que lo hace el Core. */
public class CifradoCoreUtilTest {

    private static DataInputStream abrir(JsonObject sobre, KeyPair core) throws Exception {
        return new DataInputStream(new ByteArrayInputStream(new CriptoHibrido()
                .descifrar(new Gson().fromJson(sobre, EnvoltorioClienteProxy.class), core.getPrivate())));
    }

    private static PinMfa pin() {
        return new PinMfa("123456".toCharArray());
    }

    private static String leer(DataInputStream in, int caracteres) throws IOException {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < caracteres; i++) {
            texto.append(in.readChar());
        }
        return texto.toString();
    }

    @Test
    public void cifraLasCredencialesEnElFormatoDelCoreYLasBorra() throws Exception {
        KeyPair core = ModeloFixtures.llaves();
        char[] contrasena = "S3cre!".toCharArray();
        PinMfa pin = pin();

        DataInputStream in = abrir(new CifradoCoreUtil(core.getPublic()).credenciales("ana.op", contrasena, pin), core);

        assertEquals("ana.op", in.readUTF());
        assertEquals(6, in.readUnsignedShort());
        assertEquals("S3cre!123456", leer(in, 12));
        assertEquals(-1, in.read());
        assertArrayEquals(new char[6], contrasena);
        assertThrows(IllegalStateException.class, pin::consumir);
    }

    @Test
    public void cifraSoloElPinParaResolver() throws Exception {
        KeyPair core = ModeloFixtures.llaves();

        DataInputStream in = abrir(new CifradoCoreUtil(core.getPublic()).pin(pin()), core);

        assertEquals("123456", leer(in, 6));
        assertEquals(-1, in.read());
    }

    @Test
    public void validaEnLaFrontera() throws Exception {
        CifradoCoreUtil sobres = new CifradoCoreUtil(ModeloFixtures.llaves().getPublic());
        assertFalse(CifradoCoreUtil.usuarioValido("a b"));
        assertFalse(CifradoCoreUtil.usuarioValido(null));
        assertThrows(IllegalArgumentException.class,
                () -> sobres.credenciales("a b", new char[] {'x'}, pin()));
        assertThrows(IllegalArgumentException.class,
                () -> sobres.credenciales("ana", new char[0], pin()));
    }
}

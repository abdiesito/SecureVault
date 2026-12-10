package mx.uv.fei.securevault.protocolo.cripto;

import java.time.Instant;

import mx.uv.fei.securevault.protocolo.dominio.HashSha256;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class RegistroBitacoraTest {

    private static final Instant FECHA = Instant.parse("2026-12-09T12:00:00Z");
    private static final HashSha256 GENESIS = EncadenadorBitacora.GENESIS;
    private static final HashSha256 HUELLA = new HashSha256(
            "988f1e6ff473ae4436988efdc77255678764785159b21497d31309746c544c48");

    @Test
    public void conservaLosDatosYAdmiteEventosSinActor() {
        RegistroBitacora registro = new RegistroBitacora(
                1, FECHA, null, "LOGIN_MFA", "solicitud sin autenticar", GENESIS, HUELLA);

        assertEquals(1, registro.getId());
        assertEquals(FECHA, registro.getFecha());
        assertNull(registro.getUsuarioId());
        assertEquals("LOGIN_MFA", registro.getAccion());
        assertEquals("solicitud sin autenticar", registro.getDetalle());
        assertEquals(GENESIS, registro.getHashAnterior());
        assertEquals(HUELLA, registro.getHash());
    }

    @Test
    public void exigeIdPositivoYUnaAccionCanonica() {
        assertThrows(IllegalArgumentException.class,
                () -> new RegistroBitacora(0, FECHA, null, "LOGIN_MFA", "", GENESIS, HUELLA));

        for (String accion : new String[]{null, "", "LOGIN_MFA|OK"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new RegistroBitacora(1, FECHA, null, accion, "", GENESIS, HUELLA));
        }
    }
}

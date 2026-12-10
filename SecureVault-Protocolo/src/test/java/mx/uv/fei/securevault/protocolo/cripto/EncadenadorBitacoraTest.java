package mx.uv.fei.securevault.protocolo.cripto;

import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.OptionalLong;
import mx.uv.fei.securevault.protocolo.dominio.IdUsuario;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EncadenadorBitacoraTest {

    private static final Instant AHORA = Instant.parse("2026-12-09T12:00:00Z");
    private static final IdUsuario USUARIO = new IdUsuario(7);

    @Test
    public void bitacoraEncadenaEventosConLaHuellaCanonicaDeGenesis() throws GeneralSecurityException {
        EncadenadorBitacora bitacora = new EncadenadorBitacora();
        RegistroBitacora primero = primerRegistro(bitacora);
        RegistroBitacora segundo = bitacora.crear(2, AHORA.plusSeconds(1), USUARIO,
                "REGISTRAR_ORDEN", "orden pendiente", primero.getHash());

        assertEquals("988f1e6ff473ae4436988efdc77255678764785159b21497d31309746c544c48",
                primero.getHash().getValor());
        assertEquals(OptionalLong.empty(), bitacora.verificarCadena(Arrays.asList(primero, segundo)));
        assertEquals(OptionalLong.empty(), bitacora.verificarCadena(Collections.emptyList()));
    }

    @Test
    public void bitacoraLocalizaExactamenteElRegistroIntermedioAlterado() throws GeneralSecurityException {
        EncadenadorBitacora bitacora = new EncadenadorBitacora();
        RegistroBitacora primero = primerRegistro(bitacora);
        RegistroBitacora segundo = bitacora.crear(2, AHORA, USUARIO, "REGISTRAR_ORDEN", "pendiente",
                primero.getHash());
        RegistroBitacora tercero = bitacora.crear(3, AHORA, null, "CONSULTAR_BITACORA", "rechazada",
                segundo.getHash());
        RegistroBitacora alterado = new RegistroBitacora(2, AHORA, USUARIO, "REGISTRAR_ORDEN", "autorizada",
                primero.getHash(), segundo.getHash());

        assertEquals(OptionalLong.of(2), bitacora.verificarCadena(Arrays.asList(primero, alterado, tercero)));
        assertEquals(OptionalLong.of(3), bitacora.verificarCadena(Arrays.asList(primero, tercero)));
    }

    private static RegistroBitacora primerRegistro(EncadenadorBitacora bitacora) throws GeneralSecurityException {
        return bitacora.crear(1, AHORA, USUARIO, "LOGIN_MFA", "inicio correcto", EncadenadorBitacora.GENESIS);
    }
}

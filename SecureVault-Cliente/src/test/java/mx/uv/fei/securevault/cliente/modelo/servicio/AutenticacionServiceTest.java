package mx.uv.fei.securevault.cliente.modelo.servicio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import mx.uv.fei.securevault.cliente.ModeloFixtures;
import mx.uv.fei.securevault.cliente.modelo.pojo.Sesion;
import mx.uv.fei.securevault.cliente.utilidades.CifradoCoreUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import mx.uv.fei.securevault.protocolo.dominio.PinMfa;
import mx.uv.fei.securevault.protocolo.dominio.RolUsuario;
import mx.uv.fei.securevault.protocolo.red.AccionProtocolo;
import mx.uv.fei.securevault.protocolo.red.PeticionInterna;
import mx.uv.fei.securevault.protocolo.red.RespuestaServidor;
import org.junit.Test;

/** RF-01, RF-07, CU-01, CU-06. */
public class AutenticacionServiceTest {

    private final List<PeticionInterna> enviadas = new ArrayList<>();

    private AutenticacionService servicio(RespuestaServidor respuesta) throws Exception {
        return new AutenticacionService(peticion -> {
            enviadas.add(peticion);
            return respuesta;
        }, new CifradoCoreUtil(ModeloFixtures.llaves().getPublic()));
    }

    private static Sesion iniciar(AutenticacionService servicio) throws Exception {
        return servicio.iniciar("ana", "clave".toCharArray(), new PinMfa("123456".toCharArray()));
    }

    @Test
    public void iniciaSesionConElTokenRecibido() throws Exception {
        String token = ModeloFixtures.token("{\"sub\":\"3\",\"rol\":\"OPERADOR\"}");

        Sesion sesion = iniciar(servicio(ModeloFixtures.ok("{\"tokenAcceso\":\"" + token + "\"}")));

        assertEquals(RolUsuario.OPERADOR, sesion.getRol());
        assertEquals(AccionProtocolo.LOGIN_MFA, enviadas.get(0).getAccion());
        assertNull(enviadas.get(0).getTokenAcceso());
    }

    @Test
    public void distingueCredencialesIncorrectasDeOtrosFallos() throws Exception {
        AutenticacionService rechaza = servicio(ModeloFixtures.fallo(401));

        ComunicacionProxyService.Rechazo rechazo = assertThrows(ComunicacionProxyService.Rechazo.class, () -> iniciar(rechaza));
        assertEquals("Usuario, contraseña o PIN incorrectos.", rechazo.getMessage());
        AutenticacionService sinToken = servicio(ModeloFixtures.ok(null));
        assertThrows(IOException.class, () -> iniciar(sinToken));
    }

    @Test
    public void cierraRevocandoElToken() throws Exception {
        Sesion sesion = ModeloFixtures.sesion(3, "AUDITOR");

        servicio(ModeloFixtures.ok(null)).cerrar(sesion);

        assertEquals(AccionProtocolo.REVOCAR_TOKEN, enviadas.get(0).getAccion());
        assertEquals(sesion.getToken(), enviadas.get(0).getTokenAcceso());
    }
}

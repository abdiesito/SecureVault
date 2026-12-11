package mx.uv.fei.securevault.cliente.modelo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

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
public class ServicioSesionTest {

    private final List<PeticionInterna> enviadas = new ArrayList<>();

    private ServicioSesion servicio(RespuestaServidor respuesta) throws Exception {
        return new ServicioSesion(peticion -> {
            enviadas.add(peticion);
            return respuesta;
        }, new SobreCore(ModeloFixtures.llaves().getPublic()));
    }

    private static SesionUsuario iniciar(ServicioSesion servicio) throws Exception {
        return servicio.iniciar("ana", "clave".toCharArray(), new PinMfa("123456".toCharArray()));
    }

    @Test
    public void iniciaSesionConElTokenRecibido() throws Exception {
        String token = ModeloFixtures.token("{\"sub\":\"3\",\"rol\":\"OPERADOR\"}");

        SesionUsuario sesion = iniciar(servicio(ModeloFixtures.ok("{\"tokenAcceso\":\"" + token + "\"}")));

        assertEquals(RolUsuario.OPERADOR, sesion.getRol());
        assertEquals(AccionProtocolo.LOGIN_MFA, enviadas.get(0).getAccion());
        assertNull(enviadas.get(0).getTokenAcceso());
    }

    @Test
    public void distingueCredencialesIncorrectasDeOtrosFallos() throws Exception {
        ServicioSesion rechaza = servicio(ModeloFixtures.fallo(401));

        CanalProxy.Rechazo rechazo = assertThrows(CanalProxy.Rechazo.class, () -> iniciar(rechaza));
        assertEquals("Usuario, contraseña o PIN incorrectos.", rechazo.getMessage());
        ServicioSesion sinToken = servicio(ModeloFixtures.ok(null));
        assertThrows(IOException.class, () -> iniciar(sinToken));
    }

    @Test
    public void cierraRevocandoElToken() throws Exception {
        SesionUsuario sesion = ModeloFixtures.sesion(3, "AUDITOR");

        servicio(ModeloFixtures.ok(null)).cerrar(sesion);

        assertEquals(AccionProtocolo.REVOCAR_TOKEN, enviadas.get(0).getAccion());
        assertEquals(sesion.getToken(), enviadas.get(0).getTokenAcceso());
    }
}

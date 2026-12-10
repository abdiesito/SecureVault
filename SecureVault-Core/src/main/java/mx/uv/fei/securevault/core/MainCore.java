package mx.uv.fei.securevault.core;

import java.security.MessageDigest;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

import mx.uv.fei.securevault.core.persistencia.BitacoraRepositorio;
import mx.uv.fei.securevault.core.persistencia.CifradorRepositorios;
import mx.uv.fei.securevault.core.persistencia.ConexionMySql;
import mx.uv.fei.securevault.core.persistencia.OrdenRepositorio;
import mx.uv.fei.securevault.core.persistencia.TokenRevocadoRepositorio;
import mx.uv.fei.securevault.core.persistencia.UsuarioRepositorio;
import mx.uv.fei.securevault.core.red.ManejadorPeticionProxy;
import mx.uv.fei.securevault.core.red.ServidorCoreTcp;
import mx.uv.fei.securevault.core.servicio.ServicioAuditoria;
import mx.uv.fei.securevault.core.servicio.ServicioAutenticacion;
import mx.uv.fei.securevault.core.servicio.ServicioOrdenes;
import mx.uv.fei.securevault.protocolo.cripto.AutenticadorM2M;
import mx.uv.fei.securevault.protocolo.cripto.FirmaDigitalRsa;
import mx.uv.fei.securevault.protocolo.cripto.TokenJwtService;

public final class MainCore {

    private MainCore() {
    }

    public static void main(String[] args) throws Exception {
        try (ServidorCoreTcp servidor = configurar(System.getenv())) {
            servidor.servir();
        }
    }

    public static ServidorCoreTcp configurar(Map<String, String> entorno) throws Exception {
        DataSource datos = ConexionMySql.configurar(entorno);
        CifradorRepositorios cifrador = CifradorRepositorios.desdeEntorno(entorno);
        Clock reloj = Clock.systemUTC();
        BitacoraRepositorio bitacora = new BitacoraRepositorio(datos, reloj);
        UsuarioRepositorio usuarios = new UsuarioRepositorio();
        FirmaDigitalRsa rsa = new FirmaDigitalRsa();

        try (Claves claves = new Claves()) {
            byte[] entrada = claves.leer(entorno, "SECUREVAULT_M2M_KEY");
            byte[] salida = claves.leer(entorno, "SECUREVAULT_M2M_RESPONSE_KEY");
            byte[] jwt = claves.leer(entorno, "SECUREVAULT_JWT_KEY");
            byte[] login = claves.leer(entorno, "SECUREVAULT_CORE_LOGIN_RSA_PKCS8");
            if (MessageDigest.isEqual(entrada, salida) || MessageDigest.isEqual(entrada, jwt)
                    || MessageDigest.isEqual(salida, jwt)) {
                throw new IllegalArgumentException("Las claves de entrada, respuesta y JWT deben ser distintas");
            }
            ServicioAutenticacion autenticacion = new ServicioAutenticacion(datos, usuarios,
                    new TokenRevocadoRepositorio(), cifrador, bitacora, new TokenJwtService(jwt, reloj), reloj);
            ServicioOrdenes ordenes = new ServicioOrdenes(new OrdenRepositorio(cifrador), usuarios, bitacora,
                    autenticacion, rsa, reloj);
            String accessKeyId = entorno.get("SECUREVAULT_M2M_ACCESS_KEY_ID");
            ManejadorPeticionProxy manejador = new ManejadorPeticionProxy(
                    new AutenticadorM2M(accessKeyId, entrada, reloj), new AutenticadorM2M(accessKeyId, salida, reloj),
                    autenticacion, ordenes, new ServicioAuditoria(bitacora), rsa.cargarPrivada(login), reloj);
            return new ServidorCoreTcp(ServidorCoreTcp.PUERTO, manejador);
        }
    }

    private static final class Claves implements AutoCloseable {

        private final List<byte[]> bytes = new ArrayList<>();

        private byte[] leer(Map<String, String> entorno, String nombre) {
            String dato = entorno.get(nombre);
            if (dato == null || dato.isEmpty()) {
                throw new IllegalArgumentException("Falta " + nombre);
            }
            byte[] clave = Base64.getDecoder().decode(dato);
            bytes.add(clave);
            return clave;
        }

        @Override
        public void close() {
            bytes.forEach(clave -> Arrays.fill(clave, (byte) 0));
        }
    }
}

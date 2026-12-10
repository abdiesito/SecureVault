---
verificado: 2026-12-09
contra: ProyectoFinal.pdf pp. 1–4, auditoría D-003a, implementación de Protocolo y esquema SQL
---

# Modelo de dominio y contratos

Propuesta de diseño para [[requisitos-y-tacticas]]. Los límites exactos y el formato de representación son contratos para TDD. El PDF prescribe la topología, las primitivas y los controles generales. Los puertos se fijaron en el encargo de fase 1.

## Primitivas de dominio

El límite de entrada convierte representaciones externas una sola vez. Las primitivas de valor son finales y validan al construirse. Los errores identifican el campo sin imprimir su contenido.

| Tipo | Contrato |
|---|---|
| RolUsuario | Enumeración cerrada `OPERADOR`, `AUTORIZADOR` y `AUDITOR`. `AUTORIZADOR` representa el perfil supervisor del PDF. El catálogo SQL existente usa `SUPERVISOR`; el futuro adaptador JDBC deberá traducir ese valor de forma explícita. |
| IdUsuario | `int` positivo. Forma canónica decimal sin signo ni ceros iniciales. |
| CuentaBeneficiario | `String` de exactamente 18 dígitos ASCII. Preserva los ceros iniciales. |
| MontoOrden | `BigDecimal` positivo con escala de hasta 2 y tope inclusivo de 10000000.00. Conserva el valor recibido, compara por valor numérico y rechaza entradas que requieran redondeo. La firma de orden usa dos decimales fijos y separador decimal punto. |
| DescripcionOrden | `String` de 5 a 250 unidades UTF-16 de Java. Rechaza U+0000–U+001F y U+007F. Conserva el texto recibido. |
| HashSha256 | `String` de exactamente 64 caracteres hexadecimales ASCII en minúsculas. Su uso en una verificación criptográfica requiere convertir a bytes y comparar con MessageDigest.isEqual. |
| PinMfa | Read-Once Object de seis dígitos ASCII en `char[]`. Conserva una copia privada y `consumir()` entrega otra copia y limpia el buffer interno con Arrays.fill. `close()` también lo limpia. Segunda lectura o lectura tras cerrar lanza IllegalStateException. |
| SecretoVolatil | Read-Once Object respaldado por una copia de un `byte[]` no vacío. Tiene el mismo contrato de consumo, borrado y cierre que PinMfa. |
| TokenAcceso | Resultado inmutable de verificar firma, formato y vigencia. Claims `jti` (UUID), `sub` (IdUsuario representado como cadena decimal), `rol` y `exp` (segundos desde la época Unix). El Core debe comprobar el estado de cuenta y la revocación antes de autorizar. Redactar el token completo en logs. |
| OrdenFinanciera | Agregado inmutable con UUID de solicitud, solicitante, monto, cuenta, descripción, huella de respaldo y firma. Estado pendiente o resolución firmada que añade supervisor distinto, resultado y fecha. La transición crea un valor nuevo. El respaldo transportado se verifica contra su huella antes de persistir. |

PinMfa y SecretoVolatil conservan el estado mínimo necesario para impedir otra lectura y limpiar memoria. Quien llama conserva la responsabilidad de borrar tanto el arreglo que entrega al constructor como la copia que recibe al consumir. El cierre es idempotente y el acceso al estado se serializa para que una sola lectura pueda tener éxito. Los objetos no exponen el valor en texto ni implementan igualdad por contenido. El reto MFA tiene vigencia y un único consumo. El teclado virtual reduce una vía de captura y el servidor controla intentos y vencimiento.

## DTOs del Ciclo TDD 1

Los DTOs de `mx.uv.fei.securevault.protocolo.red` son portadores del contrato inicial. La validación de tramas, la autenticación y el cifrado pertenecen a los controles de frontera de los ciclos siguientes.

| Tipo | Campos de transporte |
|---|---|
| AccionProtocolo | `LOGIN_MFA`, `REGISTRAR_ORDEN`, `LISTAR_ORDENES`, `RESOLVER_ORDEN`, `CONSULTAR_BITACORA`, `AUDITAR_BITACORA`, `REVOCAR_TOKEN`. |
| PeticionInterna | `accion` (AccionProtocolo), `tokenAcceso` y `payloadJson` (String). El token puede faltar durante el inicio de sesión. |
| RespuestaServidor | `exito` (boolean), `codigoEstado` (int), `mensaje` y `datosJson` (String). Los códigos y las reglas de respuesta quedan a cargo del despachador. |
| EnvoltorioClienteProxy | `llaveAesCifradaBase64`, `ivBase64` y `payloadCifradoBase64` (String). |
| EnvoltorioProxyCore | `accessKeyId` (String), `timestampEpochMs` (long), `nonce`, `payloadJson` y `hmacSha256Base64` (String). |

## Contratos criptográficos del Ciclo TDD 2

| Servicio | Contrato de esta fase |
|---|---|
| CriptoHibrido | Cifra bytes con una llave AES de 128 bits nueva por mensaje, IV aleatorio de 12 bytes y etiqueta de 128 bits. Usa RSA de 2048 bits con OAEP SHA-256 y MGF1-SHA256 explícitos. Los campos binarios del DTO usan Base64 estándar. Descifrar devuelve la carga únicamente después de validar la etiqueta GCM. |
| AutenticadorM2M | Usa HMAC-SHA256 sobre `accessKeyId\|timestampEpochMs\|nonce\|payloadJson` en UTF-8. La instancia vincula una PSK de al menos 32 bytes a un ID de acceso. ID y nonce son no vacíos y excluyen el separador. Con reloj inyectado, admite ±30.000 ms inclusive. El MAC viaja en Base64 estándar. |
| FirmaDigitalRsa | Genera pares RSA de 2048 bits. Carga DER X.509 para la llave pública y DER PKCS#8 para la privada. Firma con SHA256withRSA los bytes UTF-8 de `ORDEN_V1\|ordenId\|solicitanteId\|cuentaClabe\|monto\|hashDocumento\|descripcion`. UUID en texto canónico, importe con dos decimales y descripción al final para conservar barras verticales sin ambigüedad. El canon parcial del ciclo anterior carece de ruta de compatibilidad. |
| TokenJwtService | Emite HS256 con una clave independiente de al menos 32 bytes, Base64url sin relleno, UUID aleatorio por token y reloj inyectado. Verifica el MAC de los segmentos originales antes de interpretar la carga. El vencimiento es exclusivo: un token se rechaza en el instante `exp`. La cabecera admite HS256 y tipo JWT. |
| EncadenadorBitacora | Calcula SHA-256 de `id\|fecha\|usuarioId\|accion\|detalle\|hashAnterior`. Usa fecha ISO-8601 UTC, usuario vacío si no hay actor, y acción no vacía sin separador. La génesis usa 64 ceros y el ID inicial es 1. Verifica en orden el ID consecutivo, el enlace y la huella y devuelve el ID del primer registro discrepante como OptionalLong. Una lista vacía o íntegra devuelve OptionalLong.empty(). |

Provisionar las llaves criptográficas por separado y fuera del repositorio. Los detalles firmados o almacenados deben excluir secretos. Este ciclo valida la frescura del M2M. La deduplicación de nonces dentro de la ventana requiere estado compartido en el Core. El encadenamiento local no detecta por sí solo un truncamiento o un recálculo completo sin un punto de control externo confiable.

El mínimo de clave HS256 y la verificación del MAC se basan en [RFC 7518, §3.2](https://www.rfc-editor.org/rfc/rfc7518.html#section-3.2). OAEP especifica ambos resúmenes para evitar depender de los parámetros por defecto de [Java 8](https://docs.oracle.com/javase/8/docs/api/javax/crypto/spec/OAEPParameterSpec.html).

## Formato y seguridad compartidos previstos

La propuesta de protocolo completo de esta sección amplía los DTOs base. Su forma definitiva de transporte se cerrará mediante pruebas de compatibilidad y de frontera.

- El listener transfiere el socket al manejador con cola y concurrencia acotadas. Hay cierre determinista también ante rechazo o error. El Proxy aplica cuotas antes de procesar la carga. Los módulos reutilizan el patrón de las prácticas conforme a [[auditoria-practicas-del-curso]].
- TCP usa prefijo de 4 bytes sin signo en big endian, seguido por exactamente la longitud declarada del sobre UTF-8. Fijar los límites por enlace y por respaldo antes de implementar. Rechazar cero, exceso, fin prematuro, campos repetidos, tipos inesperados y versiones desconocidas.
- Encabezado de aplicación con versión, tipo, sentido, identificador UUID de mensaje, instante UTC y correlación de respuesta. Codificar los campos de entrada criptográfica en orden fijo con prefijo de longitud y UTF-8 o bytes crudos según el tipo. La versión futura del sobre deberá acordar una representación binaria común. Compartir vectores de prueba para firma, AAD y MAC.
- Firmar órdenes y resoluciones con SHA256withRSA bajo contextos distintos. La orden vincula su UUID, solicitante, monto, cuenta, descripción y huella del documento. La resolución vincula el UUID, la huella canónica de la orden firmada, el supervisor, el resultado y el desafío de un solo uso. El Core resuelve bajo actualización condicional de una orden pendiente.
- El token lleva tres segmentos `Header.Payload.Signature`. HS256, con clave de emisión del Core separada de las demás claves. El Core comprueba permisos y revocación antes del despacho. El Proxy no decide permisos de negocio.
- Registrar solo IDs, instantes y resultados sin secretos. El Core asigna secuencia y calcula SHA-256 sobre evento canónico y hash anterior. Secuencia de génesis 1 con 32 bytes cero como hash anterior. Serializar inserciones bajo un bloqueo transaccional que cubra también el primer evento y guardar cambio de negocio y evento en una transacción. La verificación compara huecos, enlaces y un punto de control externo cuando exista.

## EnvoltorioClienteProxy

Puerto TCP **8443**, receptor Proxy. Campos de sobre `version`, `tipo`, `sentido`, `mensajeId`, `instante`, `correlacion`, `claveDestinoId`, `claveAesEnvuelta`, `iv`, `cifrado` con etiqueta GCM. La carga cifrada lleva petición o respuesta. Las peticiones protegidas llevan el token dentro de la carga y las respuestas se ligan al ID de petición.

- Propuesta de cifrado híbrido RSA-OAEP con SHA-256 y MGF1-SHA256 parametrizados explícitamente, AES-128-GCM con clave efímera por sobre, IV de 12 bytes y etiqueta de 128 bits. Autenticar el encabezado canónico como AAD. Cliente fija la clave pública del Proxy en su configuración de confianza.
- Cliente transmite la clave pública efímera de respuesta y un desafío dentro de la carga cifrada. Proxy autentica la respuesta M2M y cifra la respuesta con ese desafío para el Cliente. El formato probado está en [[contratos-proxy-fase-4]].
- El receptor aplica límites antes de abrir la trama. Falla cerrada ante formato, tamaño, vigencia, autenticidad o correlación inválidos. Los rechazos de frontera son genéricos para el emisor. El Proxy solo escucha en la red accesible al cliente y oculta el direccionamiento interno.

## EnvoltorioProxyCore

Puerto TCP **9443**, receptor Core. Cabecera contiene `version`, `tipo`, `sentido`, `mensajeId`, `instante`, `correlacion`, `accessKeyId` e `iv`. Cuerpo contiene `cifrado` y `mac`. Petición y respuesta usan el mismo formato con distinto sentido.

- PSK de alta entropía aprovisionada fuera del repositorio como variable de entorno. Identificador público permite selección y rotación. Derivar claves independientes por dirección y uso con HKDF-SHA256 para HMAC-SHA256 y AES-128-GCM. HMAC cubre encabezado y cuerpo cifrado, con comparación en tiempo constante.
- Core verifica tamaño, versión, clave, MAC, frescura y reserva atómica del identificador antes de descifrar y despachar. Mantener la reserva durante toda la ventana de aceptación y compartirla entre instancias si se amplía el despliegue. Proxy verifica simétricamente respuesta y correlación. La deduplicación de tramas es independiente de la idempotencia de órdenes.
- Solo la red del Proxy alcanza el puerto del Core. Ante HMAC inválido se cierra la conexión sin ejecutar una operación. Solo el Core abre JDBC a MySQL mediante consultas parametrizadas y la cuenta aprovisionada con permisos mínimos. Mantener llaves de reposo fuera de la base de datos.

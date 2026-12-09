---
verificado: 2026-12-09
contra: ProyectoFinal.pdf pp. 1–4, estructura Maven y script SQL de esta fase
---

# Modelo de dominio y contratos

Propuesta de diseño para [[requisitos-y-tacticas]]. Los límites exactos y el formato de representación son contratos para TDD. El PDF prescribe la topología, las primitivas y los controles generales. Los puertos se fijaron en el encargo de fase 1.

## Primitivas de dominio

El límite de entrada convierte representaciones externas una sola vez. Las primitivas de valor son finales, validan al construirse y hacen copias defensivas de los arreglos que conservan o devuelven. Cada valor define su representación canónica y su igualdad por valor. Los errores de validación identifican el campo sin imprimir su contenido.

| Tipo | Contrato propuesto |
|---|---|
| RolUsuario | Enumeración cerrada OPERADOR, SUPERVISOR y AUDITOR. El Core toma el rol de su registro autorizado y compara el claim del token con el estado actual. |
| IdUsuario | Entero positivo representable por long de Java. Forma canónica decimal sin signo ni ceros iniciales. |
| CuentaBeneficiario | Identificador de 10 a 34 caracteres ASCII, dígitos y letras mayúsculas. Preserva ceros iniciales. El formato bancario definitivo está por acordar. |
| MontoOrden | BigDecimal positivo, hasta 13 dígitos enteros y 2 decimales para la moneda acordada. Canónico con dos decimales, sin exponentes ni redondeo implícito. Rechaza entradas con más de dos decimales. |
| DescripcionOrden | Texto NFC, de 1 a 500 puntos de código después de normalizar y recortar espacios ASCII exteriores. Rechaza controles y cadenas en blanco. UTF-8 al firmar. |
| HashSha256 | Exactamente 32 bytes. Copia defensiva, hexadecimal minúsculo de 64 caracteres al mostrar. Comparación de integridad con MessageDigest.isEqual. |
| PinMfa | Seis dígitos ASCII, conserva el cero inicial. Descriptor inmutable de un SecretoVolatil, con validación sin convertir a String. Su lectura efectiva es de un solo uso. |
| SecretoVolatil | Titularidad exclusiva de char[] o byte[] recibido. La referencia no cambia y el ciclo de vida interno admite una sola lectura mediante un consumidor. Arrays.fill en finally y al cerrar sin consumir. El callback no retiene ni copia el secreto. |
| TokenAcceso | Resultado inmutable de verificar firma, formato y vigencia. Claims jti UUID, sub IdUsuario, rol, iss, aud, iat y exp. Validar firma de los segmentos recibidos, emisor, audiencia, reloj, estado de cuenta y revocación antes de autorizar. Redactar el token completo en logs. |
| OrdenFinanciera | Agregado inmutable con UUID de solicitud, solicitante, monto, cuenta, descripción, huella de respaldo y firma. Estado pendiente o resolución firmada que añade supervisor distinto, resultado y fecha. La transición crea un valor nuevo. El respaldo transportado se verifica contra su huella antes de persistir. |

PinMfa y SecretoVolatil conservan el estado mínimo necesario para impedir otra lectura y limpiar memoria. No ofrecen serialización, texto con el valor ni igualdad de contenido. El reto MFA tiene vigencia y un único consumo. El teclado virtual reduce una vía de captura y el servidor controla intentos y vencimiento.

## Formato y seguridad compartidos

- TCP usa prefijo de 4 bytes sin signo en big endian, seguido por exactamente la longitud declarada del sobre UTF-8. Fijar los límites por enlace y por respaldo antes de implementar. Rechazar cero, exceso, fin prematuro, campos repetidos, tipos inesperados y versiones desconocidas.
- Encabezado de aplicación con versión, tipo, sentido, identificador UUID de mensaje, instante UTC y correlación de respuesta. Codificar los campos de entrada criptográfica en orden fijo con prefijo de longitud y UTF-8 o bytes crudos según el tipo. Los textos binarios en JSON usan Base64url sin relleno. Compartir vectores de prueba para firma, AAD y MAC.
- Firmar órdenes y resoluciones con SHA256withRSA bajo contextos distintos. La orden vincula su UUID, solicitante, monto, cuenta, descripción y huella del documento. La resolución vincula el UUID, la huella canónica de la orden firmada, el supervisor, el resultado y el desafío de un solo uso. El Core resuelve bajo actualización condicional de una orden pendiente.
- El token lleva tres segmentos `Header.Payload.Signature`. Propuesta RS256 con clave de emisión del Core separada de las de negocio. Algoritmo fijado en configuración y verificación sobre los dos primeros segmentos originales. El Proxy no decide permisos de negocio.
- Registrar solo IDs, instantes y resultados sin secretos. El Core asigna secuencia y calcula SHA-256 sobre evento canónico y hash anterior. Secuencia de génesis 1 con 32 bytes cero como hash anterior. Serializar inserciones bajo un bloqueo transaccional que cubra también el primer evento y guardar cambio de negocio y evento en una transacción. La verificación compara huecos, enlaces y un punto de control externo cuando exista.

## EnvoltorioClienteProxy

Puerto TCP **8443**, receptor Proxy. Campos de sobre `version`, `tipo`, `sentido`, `mensajeId`, `instante`, `correlacion`, `claveDestinoId`, `claveAesEnvuelta`, `iv`, `cifrado` con etiqueta GCM. La carga cifrada lleva petición o respuesta. Las peticiones protegidas llevan el token dentro de la carga y las respuestas se ligan al ID de petición.

- Propuesta de cifrado híbrido RSA-OAEP con SHA-256 y MGF1-SHA256 parametrizados explícitamente, AES-128-GCM con clave efímera por sobre, IV de 12 bytes y etiqueta de 128 bits. Autenticar el encabezado canónico como AAD. Cliente fija la clave pública del Proxy en su configuración de confianza.
- Cliente entrega su clave pública efímera de respuesta dentro de la primera carga cifrada. Proxy cifra respuestas a esa clave y firma cada sobre de respuesta con una clave de firma fijada en el cliente, cubriendo encabezado, correlación y cuerpo cifrado. El Core autentica al usuario y verifica las firmas de negocio independientemente del Proxy.
- El receptor aplica límites antes de abrir la trama. Falla cerrada ante formato, tamaño, vigencia, autenticidad o correlación inválidos. Los rechazos de frontera son genéricos para el emisor. El Proxy solo escucha en la red accesible al cliente y oculta el direccionamiento interno.

## EnvoltorioProxyCore

Puerto TCP **9443**, receptor Core. Cabecera contiene `version`, `tipo`, `sentido`, `mensajeId`, `instante`, `correlacion`, `accessKeyId` e `iv`. Cuerpo contiene `cifrado` y `mac`. Petición y respuesta usan el mismo formato con distinto sentido.

- PSK de alta entropía aprovisionada fuera del repositorio como variable de entorno. Identificador público permite selección y rotación. Derivar claves independientes por dirección y uso con HKDF-SHA256 para HMAC-SHA256 y AES-128-GCM. HMAC cubre encabezado y cuerpo cifrado, con comparación en tiempo constante.
- Core verifica tamaño, versión, clave, MAC, frescura y reserva atómica del identificador antes de descifrar y despachar. Mantener la reserva durante toda la ventana de aceptación y compartirla entre instancias si se amplía el despliegue. Proxy verifica simétricamente respuesta y correlación. La deduplicación de tramas es independiente de la idempotencia de órdenes.
- Solo la red del Proxy alcanza el puerto del Core. Ante HMAC inválido se cierra la conexión sin ejecutar una operación. Solo el Core abre JDBC a MySQL mediante consultas parametrizadas y la cuenta aprovisionada con permisos mínimos. Mantener llaves de reposo fuera de la base de datos.

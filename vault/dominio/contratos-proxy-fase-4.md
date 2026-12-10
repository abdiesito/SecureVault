---
verificado: 2026-12-09
contra: ProyectoFinal.pdf pp. 2–4, D-003a, contrato TCP del Core y API de Protocolo
---

# Contratos del Proxy en fase 4

RF-06, RNF-01, RNF-03 y RNF-07, CU-01–CU-06. La ruta es Cliente → Consola → Core conforme a [[modelo-dominio-y-contratos]] y [[contratos-core-fase-3]].

- `SECUREVAULT_PROXY_PORT` vale 8443 por defecto y `SECUREVAULT_CORE_PORT` vale 9443. `SECUREVAULT_PROXY_BIND_HOST` vale 127.0.0.1 por defecto y permite configurar la interfaz de entrada. El destino M2M permanece en loopback porque el Core implementado está ligado a esa interfaz. El Cliente solo necesita la dirección de Consola.
- `SECUREVAULT_PROXY_KEY_ID` coincide con `SECUREVAULT_M2M_ACCESS_KEY_ID` de Core. `SECUREVAULT_PROXY_PSK` y `SECUREVAULT_PROXY_RESPONSE_PSK` son claves Base64 independientes (mínimo 32 bytes), correspondientes a las dos direcciones M2M. Consola rechaza claves con la misma representación efectiva para HMAC-SHA256. `SECUREVAULT_PROXY_RSA_PKCS8` contiene DER PKCS#8 de la llave privada RSA de 2048 bits en Base64. Las tres claves son obligatorias.
- Una conexión admite una solicitud y su respuesta, cada una con prefijo de 4 bytes big endian y cuerpo de 1 a 65.536 bytes. Un tamaño inválido o truncamiento cierra el canal. La admisión usa hasta 10 conexiones por ventana deslizante de 10 s por IP, reloj monotónico y hasta 4.096 IP activas. Ocho trabajadores se encargan de sockets con plazos de lectura y admisión sin acumulación en cola.
- Cliente cifra el JSON de `PeticionInterna` con AES-GCM/RSA-OAEP usando la pública fijada del Proxy. En el mismo JSON cifrado añade `llaveRespuestaRsaBase64` (pública RSA efímera de 2048 bits en X.509 DER Base64) y `nonceRespuesta` (32 bytes aleatorios Base64). Proxy valida esos campos antes de contactar Core y reenvía solo `PeticionInterna` en el sobre firmado con timestamp y nonce M2M nuevo. El login y el PIN de resolución conservan su cifrado interno destinado a Core.
- Proxy exige HMAC válido y el mismo nonce en la respuesta M2M. Cifra para la llave efímera del Cliente un JSON con `nonceRespuesta` y `respuesta` (DTO `RespuestaServidor`). El Cliente debe comprobar su desafío antes de aceptar la respuesta. El desafío viaja únicamente dentro de los sobres cifrados. Si la respuesta autenticada de Core supera el tope de la trama del Cliente después de cifrar y codificar, Consola devuelve un error 502 cifrado con el mismo desafío y sin datos de negocio. Los rechazos de transporte cierran sin enviar detalles de red.
- La evidencia anti-sniffing usa exclusivamente valores sintéticos. Un relay de prueba captura la trama TCP cruda y la entrega intacta al socket entrante del Proxy. Se comprueba que sus bytes y el ciphertext decodificado carecen de los valores sensibles y que el destinatario legítimo completa el intercambio.

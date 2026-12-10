---
tipo: decision
id: D-003a
fecha: 2026-12-09
autor: abdi
estado: aprobada
tema: arquitectura
---

# D-003a · Alineación segura con las prácticas del curso

## Decisión

El PDF del curso fija las obligaciones. Las prácticas aportan HmacSHA256, JWT compacto, manejo separado de conexiones y consultas parametrizadas. [[auditoria-practicas-del-curso]] identifica los archivos, límites de la comparación y cambios por enlace.

## Aplicación

Se conserva AES-GCM con RSA-OAEP, las primitivas de dominio, el borrado de secretos y la PSK de despliegue por entorno. La firma de orden SHA256withRSA incorpora UUID y descripción junto con monto, cuenta, solicitante y huella del respaldo. Se versiona el canon para evitar aceptar firmas parciales del ciclo previo.

## Reutilización

Cliente usará la firma y el sobre híbrido. Consola reutilizará la apertura del sobre y HMAC M2M. Core reutilizará la verificación JWT, de orden y de bitácora, y será el único nodo JDBC. Los adaptadores TCP conservarán el modelo listener/manejador con fronteras acotadas.

## Atribución

Uri Abdiel (`abdi`) aprobó oficialmente la decisión el 2026-12-09.

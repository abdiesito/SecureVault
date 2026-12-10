# Estado de SecureVault

2026-12-09. D-001a, D-002a y D-003a están aprobadas. Los módulos implementados y verificados son **SecureVault-Protocolo**, **SecureVault-Core** y **SecureVault-Consola**.

Protocolo contiene primitivas, DTOs y servicios compartidos de criptografía. Core implementa persistencia JDBC cifrada, bitácora transaccional, MFA/TOTP, autorización, revocación JWT y listener M2M local en 9443. Una instancia temporal de MySQL 9.4 verificó TLS, el cifrado de orden y la detección de una ruptura de bitácora. [[contratos-core-fase-3]]

- **Mar (comp2, autor B)** completó el proxy TCP. Consola limita conexiones por IP y tamaño de trama, abre el sobre híbrido y autentica la petición y respuesta M2M. [[contratos-proxy-fase-4]]
- **Comp3 (autor C)** recibe SecureVault-Cliente en su estado base, con una ventana JavaFX de demostración. Queda pendiente el cliente funcional.

El 2026-12-10, `mvn clean test` con Liberica JDK 8 Full aprobó 92 pruebas, 52 de Protocolo, 16 de Core, 23 de Consola y 1 de Cliente. La prueba de Cliente comprueba el punto de arranque de JavaFX sin abrir la ventana. La captura local verificó el cifrado de ambas direcciones en el enlace de cliente. Una prueba con Core real confirmó el reenvío y la respuesta correlacionada.

Quedan pendientes la integración con el cliente JavaFX funcional, el transporte confidencial entre hosts y las evidencias del recorrido completo con MySQL. Los nonces M2M y el consumo del PIN se mantienen en memoria durante el proceso del Core. La cadena requiere anclaje externo para detectar un truncamiento válido de cola.

Lee [[requisitos-y-tacticas]] y [[sistemas]].

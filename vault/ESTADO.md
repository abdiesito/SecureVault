# Estado de SecureVault

2026-12-09. D-001a, D-002a y D-003a están aprobadas. Los módulos implementados y verificados son **SecureVault-Protocolo** y **SecureVault-Core**. El JAR de Protocolo está instalado en Maven local.

Protocolo contiene primitivas, DTOs y servicios compartidos de criptografía. Core implementa persistencia JDBC cifrada, bitácora transaccional, MFA/TOTP, autorización, revocación JWT y listener M2M local en 9443. Una instancia temporal de MySQL 9.4 verificó TLS, el cifrado de orden y la detección de una ruptura de bitácora. [[contratos-core-fase-3]]

- **Comp2 (autor B)** recibe SecureVault-Consola en su estado base. Su POM y `MainProxy` coinciden con el commit inicial del módulo. El Proxy queda pendiente de desarrollo.
- **Comp3 (autor C)** recibe SecureVault-Cliente en su estado base, con una ventana JavaFX de demostración. Queda pendiente el cliente funcional.

`mvn clean test` con Liberica JDK 8 devolvió `BUILD SUCCESS` y aprobó 68 pruebas, 52 de Protocolo y 16 de Core. Consola y Cliente compilaron como módulos base.

Quedan pendientes la integración de Consola y Cliente, el transporte confidencial entre hosts y las evidencias del recorrido completo. Los nonces M2M y el consumo del PIN se mantienen en memoria durante el proceso del Core. La cadena requiere anclaje externo para detectar un truncamiento válido de cola.

Lee [[requisitos-y-tacticas]] y [[sistemas]].

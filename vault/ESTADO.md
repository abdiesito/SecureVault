# Estado de SecureVault

2026-12-10. D-001a, D-002a, D-003a y D-005c están aprobadas. Están implementados **SecureVault-Protocolo**, **SecureVault-Core**, **SecureVault-Consola** y **SecureVault-Cliente**.

Protocolo contiene primitivas, DTOs y servicios compartidos de criptografía. Core implementa persistencia JDBC cifrada, bitácora transaccional, MFA/TOTP, autorización, revocación JWT y listener M2M local en 9443. Una instancia temporal de MySQL 9.4 verificó TLS, el cifrado de orden y la detección de una ruptura de bitácora. [[contratos-core-fase-3]]

- **Mar (comp2, autor B)** completó el proxy TCP. Consola limita conexiones por IP y tamaño de trama, abre el sobre híbrido y autentica la petición y respuesta M2M. [[contratos-proxy-fase-4]]
- **heyo (autor C)** implementó el Cliente JavaFX en MVC: inicio y cierre de sesión, carga de la llave de firma y pantallas de operador, supervisor y auditor (D-005c).

El 2026-12-10, `mvn clean test` con Oracle JDK 8u202 aprobó 150 pruebas: 52 de Protocolo, 21 de Core, 23 de Consola y 54 de Cliente. Una prueba temporal recorrió CU-01 a CU-06 con el modelo del Cliente, Proxy y Core reales sobre H2, e identificó el registro alterado. El mismo recorrido pasó sobre una instancia temporal de MySQL 8.0.46 con el script vigente y la cuenta de la aplicación. La captura local verificó el cifrado de ambas direcciones en el enlace de cliente.

Quedan pendientes el recorrido manual en la interfaz con MySQL, el plazo de 3 s del Proxy hacia el Core, la revisión con lector de pantalla, D-006c, Q-01c, Q-02c y el transporte confidencial entre hosts. Los nonces M2M y el consumo del PIN se mantienen en memoria durante el proceso del Core. La cadena requiere anclaje externo para detectar un truncamiento válido de cola.

Lee [[requisitos-y-tacticas]] y [[sistemas]]. Los diagramas de la entrega están en [[diagramas-de-entrega]].

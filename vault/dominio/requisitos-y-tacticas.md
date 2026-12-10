---
verificado: 2026-12-09
contra: ProyectoFinal.pdf completo, incluida la Ilustración 1 de la p. 2, y POM del reactor Maven
---

# Requisitos y tácticas

Fuente primaria [ProyectoFinal.pdf](../archivo/ProyectoFinal.pdf), Mtro. Ramón Gómez Romero. El objetivo de p. 1 es proteger de extremo a extremo un flujo crítico de órdenes en un entorno Zero Trust. Los ID son locales a SecureVault. Las decisiones de implementación y suites de esta matriz guían las fases TDD. [[ESTADO]] registra las suites ejecutadas. El contrato de los tipos está en [[modelo-dominio-y-contratos]].

## Requisitos funcionales

| ID | Comportamiento verificable | Origen |
|---|---|---|
| RF-01 | Autenticar usuarios con MFA, gestionar sus llaves locales en JavaFX e ingresar el PIN/MFA con teclado virtual. | p. 2, componente 1 |
| RF-02 | El operador registra monto, beneficiario, descripción y respaldo, y firma la orden con su clave privada. | p. 1, rol 1 |
| RF-03 | El supervisor consulta pendientes y comprueba la integridad y autenticidad de la firma del operador. | p. 1, rol 2 |
| RF-04 | El supervisor autoriza o rechaza con MFA y firma digital. El Core impide la resolución de una solicitud propia. | p. 1, roles 1–2 |
| RF-05 | El auditor consulta los eventos y ejecuta una verificación automática de la cadena de integridad. | pp. 1 y 4, rol 3 y evidencia de bitácora |
| RF-06 | El proxy es el punto de acceso del cliente, aplica límites y autentica cada reenvío ante el Core. | pp. 2–3, topología y componente 2 |
| RF-07 | El Core valida token, revocación y permisos en cada operación protegida. Aplica denegación por defecto para los tres roles. | pp. 1 y 3, roles y componentes 3–4 |
| RF-08 | El Core cifra datos sensibles antes de persistirlos y deja evidencia de las acciones y sus resultados en la bitácora. | p. 3, componentes 3–4 |

## Requisitos no funcionales

| ID | Atributo de calidad | Táctica y criterio de aceptación | Origen |
|---|---|---|---|
| RNF-01 | Confidencialidad | Cifrado híbrido RSA + AES con IV único para cada clave. Solo el destino autorizado del enlace puede abrir una trama que capture un observador de red. | p. 2, Ilustración 1 y p. 4, evidencia anti-sniffing |
| RNF-02 | Confidencialidad | Cifrado autenticado en reposo de los campos sensibles antes de JDBC. Clave externa a MySQL. Los valores persistidos no contienen texto sensible legible. | p. 3, componente 3 |
| RNF-03 | Autenticidad | PSK/HMAC-SHA256 por mensaje y Access Key ID. La validación de autenticidad, frescura y unicidad precede al despacho. Rechazar HMAC inválido, clave desconocida y duplicado. | p. 3, componentes 2–3. Antirrepetición propuesta |
| RNF-04 | Autenticidad | MFA y token firmado con expiración, revocación y autorización por operación. Un token inválido, expirado o revocado impide la operación. | pp. 1–3, roles y componentes 1, 3–4. Expiración propuesta |
| RNF-05 | Integridad | Primitivas de dominio inmutables y validación en el borde antes de usar datos. Entradas inválidas quedan fuera del dominio y de la persistencia. | p. 3, componente 3 |
| RNF-06 | Confidencialidad | Read-Once Objects en memoria con char[]/byte[] y Arrays.fill en salida normal y excepcional. El teclado virtual limita la exposición a capturadores de pulsaciones físicas. | p. 2, componente 1 |
| RNF-07 | Disponibilidad | Rate limiting por IP/socket, tamaño máximo antes de reservar buffers y plazos de lectura. Una conexión que excede el límite se rechaza y otra dentro de cuota puede continuar. | p. 3, componente 2. Plazos propuestos |
| RNF-08 | No Repudio | SHA256withRSA sobre datos canónicos, identidad del firmante y contexto de operación. Rechazar firma incorrecta o evidencia de resolución incongruente con la orden. | pp. 1, 3–4, roles 1–2, componente 3 y evidencia de firma |
| RNF-09 | Auditabilidad | Cadena SHA-256 con orden estricto, huella previa y formato canónico. El auditor identifica la primera ruptura. Un punto de control externo permite detectar truncamiento de cola en el intervalo cubierto. | pp. 3–4, bitácora y evidencia de integridad. Punto externo propuesto |
| RNF-10 | Integridad | JDBC con PreparedStatement y cuenta de menor privilegio. Pruebas de permisos comprueban acceso operativo limitado y que bitácora solo admite SELECT e INSERT. | p. 2, Ilustración 1 y p. 3, componente 4 |

## Casos de uso

| ID | Actor y precondiciones | Flujo principal | Alternos de rechazo | Postcondiciones |
|---|---|---|---|---|
| CU-01 | Operador, supervisor o auditor con cuenta activa y MFA enrolado. | Cliente abre canal protegido vía Proxy, obtiene un desafío de Core, captura credencial y PIN mediante teclado virtual, responde y recibe token firmado asociado al rol. | Rechazar trama, HMAC, desafío o MFA inválido. Aplicar cuota a fallos repetidos, limpiar arreglos y registrar el rechazo cuando Core lo recibe. | Token emitido y evento de acceso registrado, o sesión denegada sin token. |
| CU-02 | Operador autenticado con llave privada local y respaldo válido. | Cliente calcula la huella del respaldo, construye y firma la orden. Core verifica permisos, firma y respaldo, cifra campos y persiste la orden pendiente junto al evento. | Rechazar token, rol, sobre, prueba de firma o huella del respaldo inválidos. Mismo ID y misma orden retornan el resultado anterior. Un ID repetido con datos distintos se rechaza. | Una orden pendiente y su evento, o ninguna orden creada. |
| CU-03 | Supervisor autenticado con permiso de lectura de pendientes. | Consulta pendientes a través del proxy. Core valida autorización y firma. El cliente comprueba la firma con la clave pública registrada antes de mostrar la orden como verificable. | Rechazar token o sobre inválido. Una orden con huella o firma incorrecta carece de autorización para resolver y se registra la anomalía. | Vista autorizada de pendientes. La consulta no altera el estado de las órdenes. |
| CU-04 | Supervisor autenticado, distinto del solicitante, con una orden pendiente y desafío MFA asociado a la acción. | Confirma MFA, firma autorización o rechazo vinculado a la huella de la orden y lo envía. Core verifica de nuevo y actualiza condicionalmente el estado junto a su evento. | Rechazar token, MFA o firma inválidos, resolución propia o carrera con otra resolución. La respuesta de un reintento idéntico conserva el resultado original. | Exactamente una resolución firmada, o estado de orden intacto. |
| CU-05 | Auditor autenticado con acceso a eventos y al punto de control disponible. | Solicita eventos y verificación. Core lee una instantánea ordenada, coteja cadena y punto de control. Cliente presenta el resultado y la primera secuencia discrepante. | Rechazar sobre o token inválido. Una huella o secuencia inválida produce evidencia de ruptura. Sin punto externo se informa el alcance de la verificación. | Resultado registrado en la bitácora. Filas auditadas intactas. |
| CU-06 | Cliente autenticado para cierre de sesión y proxy configurado con PSK activa. | Cliente solicita cierre por el canal protegido. Proxy aplica límites y autentica el reenvío. Core valida token, revoca su identificador y registra el cierre. | Rechazar sobre alterado, repetición M2M, clave desconocida o token inválido. Una repetición lógica con token ya revocado carece de acceso y conserva la revocación. | Token rechazado en operaciones protegidas posteriores, o solicitud sin cambios de sesión. |

RF-06, RNF-01, RNF-03 y RNF-07 cruzan todos los casos. CU-06 hace explícito el uso de la tabla de revocación de p. 3. El MFA, los tokens y las firmas de negocio se verifican en el Core aun cuando el Proxy ya autenticó su enlace.

## Matriz de trazabilidad

Clases y suites de diseño. El inventario actual se consulta en [[mapa-sistema]]. Una fila identifica los contratos que deben fallar primero en TDD.

D-002a establece la convención obligatoria para todo el monorepo. Cada `NombreClase.java` en `src/main/java` tiene un `NombreClaseTest.java` dedicado en el mismo paquete, bajo `src/test/java` del mismo módulo. Cada prueba unitaria pertenece al archivo de su clase bajo prueba. En la matriz, una fila puede citar varias clases de prueba individuales cuando el requisito cruza varios componentes.

| Requisito | CU | Módulo / clase | Suite de test TDD |
|---|---|---|---|
| RF-01 | CU-01 | SecureVault-Cliente / TecladoMfa y GestorLlaves; SecureVault-Core / ServicioAutenticacion | TecladoMfaTest, GestorLlavesTest, ServicioAutenticacionTest |
| RF-02 | CU-02 | SecureVault-Core / ServicioOrdenes; SecureVault-Protocolo / OrdenFinanciera y FirmaDigitalRsa | ServicioOrdenesTest, OrdenFinancieraTest, FirmaDigitalRsaTest |
| RF-03 | CU-03 | SecureVault-Core / ServicioOrdenes; SecureVault-Protocolo / FirmaDigitalRsa | ServicioOrdenesTest, FirmaDigitalRsaTest |
| RF-04 | CU-04 | SecureVault-Core / ServicioOrdenes | ServicioOrdenesTest |
| RF-05 | CU-05 | SecureVault-Core / ServicioAuditoria y BitacoraRepositorio | ServicioAuditoriaTest, BitacoraRepositorioTest, PentestingControladoTest |
| RF-06 | CU-01–CU-06 | SecureVault-Consola / PuenteProxyCore y ServidorProxyTcp; SecureVault-Core / ServidorCoreTcp y ManejadorPeticionProxy; SecureVault-Protocolo / AccionProtocolo, PeticionInterna, RespuestaServidor y ambos envoltorios | PuenteProxyCoreTest, ServidorProxyTcpTest, ServidorCoreTcpTest, ManejadorPeticionProxyTest, AccionProtocoloTest, PeticionInternaTest, RespuestaServidorTest, EnvoltorioClienteProxyTest, EnvoltorioProxyCoreTest |
| RF-07 | CU-02–CU-06 | SecureVault-Core / ServicioAutenticacion y TokenRevocadoRepositorio | ServicioAutenticacionTest, TokenRevocadoRepositorioTest |
| RF-08 | CU-02, CU-04–CU-06 | SecureVault-Core / OrdenRepositorio, CifradorRepositorios y BitacoraRepositorio | OrdenRepositorioTest, CifradorRepositoriosTest, BitacoraRepositorioTest |
| RNF-01 | CU-01–CU-06 | SecureVault-Protocolo / CriptoHibrido y ambos envoltorios; SecureVault-Consola / ServidorProxyTcp | CriptoHibridoTest, EnvoltorioClienteProxyTest, EnvoltorioProxyCoreTest, ServidorProxyTcpTest |
| RNF-02 | CU-02, CU-04 | SecureVault-Core / CifradorRepositorios | CifradorRepositoriosTest |
| RNF-03 | CU-01–CU-06 | SecureVault-Protocolo / AutenticadorM2M y EnvoltorioProxyCore; SecureVault-Core / ManejadorPeticionProxy; SecureVault-Consola / PuenteProxyCore | AutenticadorM2MTest, EnvoltorioProxyCoreTest, ManejadorPeticionProxyTest, PuenteProxyCoreTest |
| RNF-04 | CU-01–CU-06 | SecureVault-Core / ServicioAutenticacion y ManejadorPeticionProxy; SecureVault-Protocolo / TokenJwtService y TokenAcceso | ServicioAutenticacionTest, ManejadorPeticionProxyTest, TokenJwtServiceTest, TokenAccesoTest, PentestingControladoTest |
| RNF-05 | CU-01–CU-06 | SecureVault-Protocolo / primitivas de [[modelo-dominio-y-contratos]] | RolUsuarioTest, IdUsuarioTest, CuentaBeneficiarioTest, MontoOrdenTest, DescripcionOrdenTest, HashSha256Test |
| RNF-06 | CU-01, CU-04 | SecureVault-Cliente / TecladoMfa; SecureVault-Protocolo / PinMfa y SecretoVolatil | TecladoMfaTest, PinMfaTest, SecretoVolatilTest |
| RNF-07 | CU-01–CU-06 | SecureVault-Consola / LimitadorTasaIp y LectorTramaAcotada | LimitadorTasaIpTest, LectorTramaAcotadaTest |
| RNF-08 | CU-02–CU-04 | SecureVault-Protocolo / FirmaDigitalRsa; SecureVault-Core / ServicioOrdenes | FirmaDigitalRsaTest, ServicioOrdenesTest, PentestingControladoTest |
| RNF-09 | CU-05 | SecureVault-Protocolo / EncadenadorBitacora y RegistroBitacora; SecureVault-Core / BitacoraRepositorio y ServicioAuditoria | BitacoraRepositorioTest, ServicioAuditoriaTest, EncadenadorBitacoraTest, RegistroBitacoraTest, PentestingControladoTest |
| RNF-10 | CU-02–CU-06 | SecureVault-Core / ConexionMySql y repositorios; database / securevault.sql | ConexionMySqlTest, UsuarioRepositorioTest, OrdenRepositorioTest, BitacoraRepositorioTest, TokenRevocadoRepositorioTest |

## Entregable A · Ingeniería de software

Las fichas CU especifican flujos normales y alternos. Este diagrama relaciona los tres actores con sus casos de uso.

```mermaid
flowchart LR
    O[Operador]
    S[Supervisor]
    A[Auditor]
    subgraph V[SecureVault]
        C1([CU-01 Autenticar])
        C2([CU-02 Registrar orden])
        C3([CU-03 Consultar pendientes])
        C4([CU-04 Resolver orden])
        C5([CU-05 Auditar bitácora])
        C6([CU-06 Cerrar sesión])
    end
    O --- C1 & C2 & C6
    S --- C1 & C3 & C4 & C6
    A --- C1 & C5 & C6
```

Secuencia de sesión y control de frontera, CU-01 y CU-06.

```mermaid
sequenceDiagram
    actor U as Usuario
    participant C as Cliente JavaFX
    participant P as Proxy
    participant K as Core
    participant D as MySQL
    U->>C: Inicia sesión
    C->>P: Solicita desafío por canal protegido
    P->>K: Reenvío autenticado después de aplicar límites
    K-->>P: Desafío
    P-->>C: Desafío correlacionado
    C->>P: Responde con credencial y MFA protegidos
    P->>K: Reenvío autenticado
    K->>D: Consulta cuenta y registra resultado
    alt Sesión autorizada
        K-->>P: Token firmado
        P-->>C: Token dentro del sobre cifrado
        U->>C: Cierra sesión
        C->>P: Solicitud protegida con token
        P->>K: Reenvío autenticado
        K->>D: Registra revocación y evento
        K-->>P: Confirmación
        P-->>C: Confirmación
    else Solicitud inválida
        K-->>P: Rechazo genérico
        P-->>C: Rechazo correlacionado
    end
```

Secuencia de órdenes y auditoría, CU-02 a CU-05.

```mermaid
sequenceDiagram
    participant C as Cliente JavaFX por rol
    participant P as Proxy
    participant K as Core
    participant D as MySQL
    C->>P: CU-02 Orden firmada y respaldo
    P->>K: Reenvío autenticado
    K->>D: Guarda orden cifrada y evento
    K-->>P: Orden pendiente
    P-->>C: Confirmación
    C->>P: CU-03 Consulta autorizada de pendientes
    P->>K: Reenvío autenticado
    K->>D: Lee órdenes pendientes
    K-->>P: Órdenes y evidencia de firma
    P-->>C: Vista para verificación
    C->>P: CU-04 Resolución firmada con MFA
    P->>K: Reenvío autenticado
    K->>D: Resuelve condicionalmente y registra evento
    K-->>P: Resultado
    P-->>C: Resultado
    C->>P: CU-05 Consulta de bitácora
    P->>K: Reenvío autenticado
    K->>D: Lee instantánea ordenada
    K->>K: Verifica cadena y punto de control disponible
    K->>D: Anexa resultado de auditoría
    K-->>P: Estado de integridad
    P-->>C: Estado de integridad
```

## Entregable B · Ingeniería de seguridad

Evaluación preliminar del diseño según p. 4. Las debilidades son hipótesis de revisión. Las categorías se asignan por analogía con [OWASP Top 10:2025](https://top10.owasp.org/2025/).

| Bug potencial | Vulnerabilidad | Amenaza | Riesgo | OWASP | Control |
|---|---|---|---|---|---|
| Escribir cargas en claro por TCP | Datos sensibles legibles en tránsito | Observación de la red | Exposición de órdenes y credenciales | A04 Fallos criptográficos | RNF-01 |
| Construir SQL por concatenación | Entrada de usuario interpretada como consulta | Manipulación de operaciones en MySQL | Lectura o cambios fuera de la operación prevista | A05 Inyección | RNF-10 |
| Aceptar claims antes de validar la firma | Identidad y rol sin autenticar | Suplantación de cuenta | Emisión o resolución atribuida a otra persona | A07 Fallos de autenticación | RNF-04 |
| Admitir conexiones y tramas sin presupuesto | Agotamiento de sockets, memoria o trabajadores | Saturación del servicio | Órdenes legítimas indisponibles | A06 Diseño inseguro | RNF-07 |
| Conceder UPDATE a la cuenta de bitácora | Evidencia modificable por el servicio | Ocultamiento de acciones | Pérdida de capacidad de atribución y auditoría | A09 Fallos de registro y alertas | RNF-09, RNF-10 |
| Conservar credenciales como String | Secretos retenidos en memoria | Exposición por inspección del proceso | Reutilización de credenciales | A06 Diseño inseguro | RNF-06 |

### Evidencias previstas

| Escenario del PDF | Evidencia de aceptación | Estado |
|---|---|---|
| Confidencialidad de tráfico | Captura del intercambio de prueba con datos sintéticos. Los valores protegidos no aparecen en claro y el destinatario legítimo completa la operación. | Verificado en socket local 8443 con Core de prueba. Evidencia del recorrido final pendiente, RNF-01 |
| Integridad de bitácora | Captura del Auditor al verificar un juego de datos de prueba con una ruptura conocida. Debe indicar la primera secuencia incongruente. | Pendiente de integración, RNF-09 |
| Integridad de token o firma | Salida del test con una entrada sintética de firma inválida, respuesta de rechazo y estado de negocio intacto. | Pendiente de integración, RNF-04 y RNF-08 |

## Entrega académica

p. 5. Entregar código Cliente/Proxy/Core, script con datos y documentación A y B el 11 de diciembre de 2026. Stack JDK 8, JavaFX, MySQL y Sockets TCP/IP. La gestión de versiones se realiza en GitHub (p. 4).

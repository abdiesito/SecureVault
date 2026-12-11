---
verificado: 2026-12-11 (ProyectoFinal.pdf pp. 3–4 y el código de Cliente, Consola y Core en el commit 9dd1746)
---

# SecureVault · Diagramas de entrega

Diagramas del entregable A que pide el PDF en pp. 3–4: casos de uso y secuencia. La descripción detallada de cada caso está en la sección "Casos de uso" de [[requisitos-y-tacticas]], junto con la matriz de RF y RNF. Aquí se dibuja **lo implementado**; las diferencias con las fichas están al final.

## Diagrama de casos de uso

Los tres roles de RF-07 son especializaciones del actor Usuario, que reúne los casos comunes. La flecha entre actores es la generalización de UML (Mermaid no dibuja el triángulo hueco) y la línea sin punta es una asociación. El Core vuelve a comprobar el rol en cada operación.

```mermaid
flowchart LR
    U["«actor»<br/>Usuario"]
    O["«actor»<br/>Operador"]
    S["«actor»<br/>Supervisor"]
    A["«actor»<br/>Auditor"]
    subgraph V["SecureVault"]
        C1([CU-01 Autenticar])
        C2([CU-02 Registrar orden])
        C3([CU-03 Consultar pendientes])
        C4([CU-04 Resolver orden])
        C5([CU-05 Auditar bitácora])
        C6([CU-06 Cerrar sesión])
    end
    U ~~~ O & S & A
    O --> U
    S --> U
    A --> U
    U --- C1
    O --- C2
    S --- C3
    S --- C4
    A --- C5
    U --- C6
```

## Diagramas de secuencia

Notación: flecha llena para la llamada, punteada para el retorno, barra para la activación; `alt`, `opt`, `loop` y `break` son los fragmentos combinados de UML. En un `break` la secuencia termina ahí.

### Canal común a todos los casos

Cada operación de CU-01 a CU-06 viaja así (RF-06, RNF-01, RNF-03, RNF-07). Los demás diagramas lo citan con `ref`. El formato de las tramas está en [[contratos-proxy-fase-4]]. El enlace Proxy–Core es TCP local autenticado, sin cifrado de transporte.

```mermaid
%%{init: {"sequence": {"mirrorActors": false}}}%%
sequenceDiagram
    autonumber
    participant C as :ClienteJavaFX
    participant P as :Proxy
    participant K as :Core
    activate C
    C->>C: Genera llaves de respuesta y nonce
    C->>P: Sobre híbrido RSA y AES para el Proxy
    activate P
    P->>P: Aplica límite de conexiones por IP
    break Cuota excedida o sin trabajadores libres
        P--)C: Cierra la conexión
    end
    P->>P: Lee trama acotada y descifra
    break Trama o sobre inválido
        P--)C: Cierra la conexión
    end
    P->>K: Petición con Access Key ID y HMAC-SHA256
    activate K
    K->>K: Verifica HMAC, vigencia y nonce único
    break Sobre M2M rechazado
        K--)P: Cierra la conexión
        P--)C: Cierra la conexión
    end
    K->>K: Atiende el caso de uso
    K--)P: Respuesta firmada con HMAC
    deactivate K
    P->>P: Verifica nonce y HMAC de la respuesta
    break Respuesta no auténtica o Core sin responder a tiempo
        P--)C: Cierra la conexión
    end
    P--)C: Respuesta cifrada para la llave del Cliente
    deactivate P
    C->>C: Descifra y compara el nonce
    deactivate C
```

En cualquier caso protegido, una base de datos no disponible devuelve 503 y una petición mal formada devuelve 400. Si la respuesta no cabe en la trama del Cliente, el Proxy entrega un 502.

### CU-01 · Autenticar

Inicio de sesión en un paso con contraseña y PIN (RF-01, RNF-04, RNF-06). Las credenciales van cifradas para el Core, de modo que el Proxy no puede leerlas.

```mermaid
%%{init: {"sequence": {"mirrorActors": false}}}%%
sequenceDiagram
    autonumber
    actor U as Usuario
    participant C as :ClienteJavaFX
    participant K as :Core
    participant D as :MySQL
    U->>C: Usuario, contraseña y PIN, pulsa Ingresar
    activate C
    C->>C: Cifra las credenciales para el Core y borra los arreglos
    Note over C,K: ref Canal común, a través del Proxy
    C->>K: LOGIN_MFA(credenciales cifradas)
    activate K
    K->>D: SELECT usuario por login
    activate D
    D--)K: cuenta o vacío
    deactivate D
    K->>K: Verifica contraseña PBKDF2
    opt Cuenta activa y contraseña correcta
        K->>K: Valida el PIN y, si coincide, lo marca como usado
    end
    K->>D: INSERT bitácora LOGIN_MFA aceptada o denegada
    activate D
    D--)K: confirmación
    deactivate D
    alt Cuenta activa y ambos factores correctos
        K--)C: 200 token firmado, vigente 300 s
        C--)U: Pantalla de su rol
    else Rechazo
        K--)C: 401 sin token
        C--)U: Usuario, contraseña o PIN incorrectos
    end
    deactivate K
    deactivate C
```

### CU-02 · Registrar orden

El operador firma con su llave privada local (RF-02, RF-08, RNF-02, RNF-08).

```mermaid
%%{init: {"sequence": {"mirrorActors": false}}}%%
sequenceDiagram
    autonumber
    actor U as Operador
    participant C as :ClienteJavaFX
    participant K as :Core
    participant D as :MySQL
    Note over U,C: Antes cargó su llave PKCS12 (D-006c)
    U->>C: Cuenta, monto, descripción y respaldo, pulsa Registrar
    activate C
    C->>C: Calcula SHA-256 del respaldo y firma la orden
    Note over C,K: ref Canal común, a través del Proxy
    C->>K: REGISTRAR_ORDEN(token, orden, respaldo, firma)
    activate K
    K->>K: validarToken(token)
    K->>D: SELECT cuenta y token revocado
    activate D
    D--)K: filas
    deactivate D
    break Token alterado, vencido, revocado o cuenta inactiva
        K--)C: 401
        C--)U: Vuelve al inicio de sesión
    end
    K->>K: Construye las primitivas de dominio
    break Dato fuera de las reglas del dominio
        K--)C: 400
        C--)U: El servidor no aceptó los datos
    end
    K->>D: SELECT llave pública del operador y orden con ese ID
    activate D
    D--)K: filas
    deactivate D
    K->>K: Comprueba rol, huella, firma e ID nuevo
    alt Orden aceptada
        K->>D: INSERT orden cifrada en estado PENDIENTE
        activate D
        D--)K: confirmación
        deactivate D
        K->>D: INSERT bitácora REGISTRAR_ORDEN aceptada
        activate D
        D--)K: confirmación
        deactivate D
        K--)C: 200
        C--)U: Orden registrada
    else Orden denegada
        K->>D: INSERT bitácora REGISTRAR_ORDEN denegada
        activate D
        D--)K: confirmación
        deactivate D
        K--)C: 403
        C->>K: LISTAR_ORDENES(token, ID), ver CU-03
        K--)C: La orden guardada o 404
        alt Ya existe con los mismos datos
            C--)U: Orden registrada, el reintento no duplica
        else No existe o difiere
            C--)U: Operación denegada
        end
    end
    deactivate K
    deactivate C
```

### CU-03 · Consultar pendientes

La firma del solicitante la verifica el Core antes de entregar la orden (RF-03, RNF-08). El operador usa la misma operación para ver sus propias órdenes.

```mermaid
%%{init: {"sequence": {"mirrorActors": false}}}%%
sequenceDiagram
    autonumber
    actor U as Supervisor
    participant C as :ClienteJavaFX
    participant K as :Core
    participant D as :MySQL
    U->>C: Abre la pantalla o pulsa Actualizar
    activate C
    Note over C,K: ref Canal común, a través del Proxy
    C->>K: LISTAR_ORDENES(token)
    activate K
    K->>K: validarToken(token)
    K->>D: SELECT cuenta y token revocado
    activate D
    D--)K: filas
    deactivate D
    break Token alterado, vencido, revocado o cuenta inactiva
        K--)C: 401
        C--)U: Vuelve al inicio de sesión
    end
    K->>D: SELECT hasta 100 IDs en estado PENDIENTE
    activate D
    D--)K: IDs
    deactivate D
    K->>D: INSERT bitácora LISTAR_ORDENES
    activate D
    D--)K: confirmación
    deactivate D
    K--)C: 200 IDs
    deactivate K
    C--)U: Lista de pendientes
    deactivate C
    U->>C: Selecciona una orden
    activate C
    C->>K: LISTAR_ORDENES(token, ID)
    activate K
    K->>K: validarToken(token)
    K->>D: SELECT cuenta y token revocado
    activate D
    D--)K: filas
    deactivate D
    break Token alterado, vencido, revocado o cuenta inactiva
        K--)C: 401
        C--)U: Vuelve al inicio de sesión
    end
    K->>D: SELECT orden y llave pública del solicitante
    activate D
    D--)K: filas
    deactivate D
    K->>K: Descifra y verifica acceso, huella y firma
    K->>D: INSERT bitácora CONSULTAR_ORDEN aceptada o denegada
    activate D
    D--)K: confirmación
    deactivate D
    alt Orden pendiente e íntegra
        K--)C: 200 datos de la orden
        C--)U: Detalle, firma verificada por el servidor
    else No disponible o firma inválida
        K--)C: 404
        C--)U: La orden ya no está disponible
    end
    deactivate K
    deactivate C
```

### CU-04 · Resolver orden

Autorización o rechazo con MFA y firma (RF-04, RNF-04, RNF-08).

```mermaid
%%{init: {"sequence": {"mirrorActors": false}}}%%
sequenceDiagram
    autonumber
    actor U as Supervisor
    participant C as :ClienteJavaFX
    participant K as :Core
    participant D as :MySQL
    Note over U,C: Antes cargó su llave PKCS12 y eligió una orden (CU-03)
    U->>C: Captura un PIN nuevo en el teclado virtual
    U->>C: Pulsa Autorizar o Rechazar
    activate C
    C->>U: Pide confirmación con monto y cuenta
    U--)C: Respuesta
    break El supervisor cancela
        C--)U: No se envía nada
    end
    C->>C: Firma la decisión ligada a la firma del operador y cifra el PIN
    Note over C,K: ref Canal común, a través del Proxy
    C->>K: RESOLVER_ORDEN(token, ID, decisión, firma, PIN cifrado)
    activate K
    K->>K: validarToken(token)
    K->>D: SELECT cuenta y token revocado
    activate D
    D--)K: filas
    deactivate D
    break Token alterado, vencido, revocado o cuenta inactiva
        K--)C: 401
        C--)U: Vuelve al inicio de sesión
    end
    K->>K: Descifra el PIN
    K->>D: SELECT orden y llaves públicas
    activate D
    D--)K: filas
    deactivate D
    K->>K: Verifica rol, estado, que sea ajena, firmas y PIN
    opt Todas las comprobaciones pasan
        K->>D: UPDATE orden solo si sigue PENDIENTE
        activate D
        D--)K: filas afectadas
        deactivate D
    end
    K->>D: INSERT bitácora RESOLVER_ORDEN aceptada o denegada
    activate D
    D--)K: confirmación
    deactivate D
    alt Se actualizó la orden
        K--)C: 200
        C--)U: Orden autorizada o rechazada
    else Alguna comprobación falló
        K--)C: 403, la orden no cambia
        C--)U: Operación denegada
    end
    deactivate K
    deactivate C
```

### CU-05 · Auditar bitácora

Consulta y verificación de la cadena SHA-256, dos acciones independientes en la pantalla (RF-05, RNF-09).

```mermaid
%%{init: {"sequence": {"mirrorActors": false}}}%%
sequenceDiagram
    autonumber
    actor U as Auditor
    participant C as :ClienteJavaFX
    participant K as :Core
    participant D as :MySQL
    U->>C: Pulsa Consultar
    activate C
    Note over C,K: ref Canal común, a través del Proxy
    C->>K: CONSULTAR_BITACORA(token)
    activate K
    K->>K: validarToken(token)
    K->>D: SELECT cuenta y token revocado
    activate D
    D--)K: filas
    deactivate D
    break Token alterado, vencido, revocado o cuenta inactiva
        K--)C: 401
        C--)U: Vuelve al inicio de sesión
    end
    break El rol no es auditor
        K--)C: 403
        C--)U: Operación denegada
    end
    K->>D: SELECT los 100 eventos más recientes
    activate D
    D--)K: eventos
    deactivate D
    K->>D: INSERT bitácora CONSULTAR_BITACORA
    activate D
    D--)K: confirmación
    deactivate D
    K--)C: 200 eventos
    deactivate K
    C--)U: Lista de eventos
    deactivate C
    U->>C: Pulsa Verificar cadena
    activate C
    C->>K: AUDITAR_BITACORA(token)
    activate K
    K->>K: validarToken(token)
    K->>D: SELECT cuenta y token revocado
    activate D
    D--)K: filas
    deactivate D
    break Token alterado, vencido, revocado o cuenta inactiva
        K--)C: 401
        C--)U: Vuelve al inicio de sesión
    end
    Note over K: Exige de nuevo el rol auditor
    K->>D: SELECT todos los eventos en orden
    activate D
    D--)K: eventos
    deactivate D
    loop Cada registro, hasta la primera ruptura
        K->>K: Verifica secuencia, huella previa y huella propia
    end
    alt Cadena íntegra
        K->>D: INSERT bitácora AUDITAR_BITACORA
        activate D
        D--)K: confirmación
        deactivate D
        K--)C: 200 íntegra
        C--)U: Íntegra, no detecta un recorte del final
    else Ruptura
        K--)C: 200 primera secuencia rota
        C--)U: Cadena rota en ese registro
    end
    deactivate K
    deactivate C
```

### CU-06 · Cerrar sesión

El Cliente sale de inmediato y pide al Core revocar el token (RF-07, RNF-04).

```mermaid
%%{init: {"sequence": {"mirrorActors": false}}}%%
sequenceDiagram
    autonumber
    actor U as Usuario
    participant C as :ClienteJavaFX
    participant K as :Core
    participant D as :MySQL
    U->>C: Pulsa Cerrar sesión
    activate C
    C->>C: Olvida la sesión y la llave de firma
    C--)U: Pantalla de inicio, cerrando sesión
    Note over C,K: ref Canal común, a través del Proxy
    C->>K: REVOCAR_TOKEN(token)
    activate K
    K->>K: validarToken(token)
    K->>D: SELECT cuenta y token revocado
    activate D
    D--)K: filas
    deactivate D
    alt Token vigente
        K->>D: INSERT token revocado y evento REVOCAR_TOKEN
        activate D
        D--)K: confirmación
        deactivate D
        K--)C: 200
    else Token alterado, vencido, revocado o cuenta inactiva
        K--)C: 401
    end
    deactivate K
    alt El Core confirmó
        C--)U: Sesión cerrada
    else Rechazo o sin respuesta
        C--)U: Saliste, pero el servidor no confirmó el cierre
    end
    deactivate C
```

## Diferencias entre las fichas de caso de uso y lo implementado

| Caso | La ficha describe | El sistema hace | Registro |
|---|---|---|---|
| CU-01 | Desafío previo del Core | Un solo paso con contraseña y PIN | Q-02c |
| CU-01 | Cuota a fallos repetidos | Límite de conexiones en el Proxy, sin bloqueo de cuenta | RNF-07 |
| CU-03 | El Cliente verifica la firma del operador | La verifica el Core; el protocolo no entrega la llave pública | Q-01c |
| CU-04 | Desafío MFA asociado a la acción y reintento con el mismo resultado | PIN del periodo vigente; repetir una resolución se deniega | RF-04 |
| CU-05 | Punto de control externo y resultado siempre registrado | Sin punto externo; una ruptura no se anexa a la cadena dañada | RNF-09 |

El modelo entidad-relación, que el PDF no pide como entregable, está en [[modelo-de-datos]].

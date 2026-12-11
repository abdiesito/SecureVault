---
verificado: 2026-12-10
contra: database/securevault.sql, OrdenRepositorio y UsuarioRepositorio del Core
---

# Modelo de datos

Tablas, modelo entidad-relación y modelo relacional en 3FN de la base `securevault`. El script `database/securevault.sql` es la fuente de tipos, restricciones y permisos.

## Modelo entidad-relación

Atributos conceptuales. El prefijo `/` en el comentario marca un dato derivado.

```mermaid
erDiagram
    ROL ||--o{ USUARIO : clasifica
    USUARIO ||--o{ ORDEN : solicita
    USUARIO |o--o{ ORDEN : resuelve
    USUARIO |o--o{ EVENTO : genera

    ROL {
        string codigo PK
    }
    USUARIO {
        int id PK
        string login UK
        string nombre
        string apellido_paterno
        string apellido_materno
        string correo UK
        bytes verificador_contrasena
        bytes clave_publica_rsa
        bytes secreto_mfa
        boolean activo
    }
    ORDEN {
        uuid id PK
        string cuenta_beneficiaria
        decimal monto
        string descripcion
        bytes respaldo
        bytes huella_respaldo "/ SHA-256 del respaldo"
        string estado
        bytes firma_solicitante
        bytes firma_supervisor
        datetime creada_en
        datetime resuelta_en
    }
    EVENTO {
        int secuencia PK
        datetime evento_en
        string tipo
        string resultado
        uuid referencia
        bytes hash_anterior
        bytes hash_evento UK
    }
    TOKEN_REVOCADO {
        uuid token_id PK
        datetime vence_en
        datetime revocado_en
    }
```

| Relación | Cardinalidad | Regla |
|---|---|---|
| ROL clasifica USUARIO | 1 a N | Todo usuario tiene exactamente un rol |
| USUARIO solicita ORDEN | 1 a N | Toda orden tiene un solicitante |
| USUARIO resuelve ORDEN | 0..1 a N | Vacío mientras está pendiente; distinto del solicitante |
| USUARIO genera EVENTO | 0..1 a N | Un evento puede no tener usuario identificado |

`TOKEN_REVOCADO` no se relaciona con otra entidad. `EVENTO.referencia` guarda un UUID sin llave foránea.

## Modelo relacional

Llave primaria en **negritas**, llave foránea en *cursivas*, `?` admite nulo.

- roles(**codigo**)
- usuarios(**id**, login, nombre, apellido_paterno, apellido_materno?, correo, *rol_codigo*, verificador_contrasena, clave_publica_rsa, secreto_mfa_cifrado, activo)
- ordenes(**id**, *solicitante_id*, *supervisor_id*?, estado, datos_cifrados, respaldo_cifrado, huella_respaldo, firma_solicitante, firma_supervisor?, creada_en, resuelta_en?)
- tokens_revocados(**token_id**, vence_en, revocado_en)
- bitacora_seguridad(**secuencia**, evento_en, *actor_id*?, tipo, resultado, referencia?, hash_anterior, hash_evento)

Llaves foráneas: `usuarios.rol_codigo → roles.codigo`; `ordenes.solicitante_id → usuarios.id`; `ordenes.supervisor_id → usuarios.id`; `bitacora_seguridad.actor_id → usuarios.id`. Llaves alternas: `usuarios.login`, `usuarios.correo` y `bitacora_seguridad.hash_evento`.

## Normalización

| Tabla | 1FN | 2FN | 3FN |
|---|---|---|---|
| roles | Cumple | Cumple | Cumple |
| usuarios | Cumple | Cumple | Cumple: `login` y `correo` son llaves alternas |
| ordenes | Ver nota 1 | Cumple | Ver nota 2 |
| tokens_revocados | Cumple | Cumple | Cumple |
| bitacora_seguridad | Cumple | Cumple | Cumple: `hash_evento` es llave alterna |

- **1FN:** cada columna guarda un solo valor y no hay grupos repetidos. Nombre y cada apellido van en su columna.
- **2FN:** todas las llaves primarias son de una columna, así que no hay dependencias parciales.
- **3FN:** ningún atributo que no es llave determina a otro, salvo lo señalado.

1. `datos_cifrados` reúne cuenta, monto y descripción en un solo valor cifrado (RNF-02). La base lo trata como indivisible y nunca consulta sus partes. En el modelo lógico son tres atributos atómicos de la orden.
2. `huella_respaldo` se deriva del respaldo: `id → respaldo → huella_respaldo` es una dependencia transitiva. En 3FN estricta es un atributo calculado y no se almacena. Se conserva como redundancia controlada, porque la orden se firma con esa huella.

`bitacora_seguridad.hash_anterior` repite el `hash_evento` del registro previo. Es una dependencia entre filas, ajena a las formas normales, y forma la cadena que detecta alteraciones (RNF-05).

## Diccionario de tablas

### roles

| Columna | Tipo | Nulo | Llave | Contenido |
|---|---|---|---|---|
| codigo | VARCHAR(24) | No | PK | `OPERADOR`, `SUPERVISOR` o `AUDITOR` |

### usuarios

| Columna | Tipo | Nulo | Llave | Contenido |
|---|---|---|---|---|
| id | BIGINT UNSIGNED | No | PK | Autoincremental |
| login | VARCHAR(64) | No | UK | Nombre de acceso |
| nombre | VARCHAR(80) | No | | Nombre o nombres |
| apellido_paterno | VARCHAR(80) | No | | Primer apellido |
| apellido_materno | VARCHAR(80) | Sí | | Segundo apellido |
| correo | VARCHAR(254) | No | UK | Correo de contacto |
| rol_codigo | VARCHAR(24) | No | FK | Rol |
| verificador_contrasena | VARBINARY(255) | No | | Sal y derivado PBKDF2 |
| clave_publica_rsa | VARBINARY(2048) | No | | Verifica sus firmas |
| secreto_mfa_cifrado | VARBINARY(512) | No | | Semilla TOTP cifrada |
| activo | BOOLEAN | No | | Cuenta habilitada |

### ordenes

| Columna | Tipo | Nulo | Llave | Contenido |
|---|---|---|---|---|
| id | BINARY(16) | No | PK | UUID |
| solicitante_id | BIGINT UNSIGNED | No | FK | Operador que registra |
| supervisor_id | BIGINT UNSIGNED | Sí | FK | Quien resuelve |
| estado | ENUM | No | | `PENDIENTE`, `AUTORIZADA`, `RECHAZADA` |
| datos_cifrados | MEDIUMBLOB | No | | Cuenta, monto y descripción |
| respaldo_cifrado | MEDIUMBLOB | No | | Documento de respaldo |
| huella_respaldo | BINARY(32) | No | | SHA-256 |
| firma_solicitante | VARBINARY(1024) | No | | Firma RSA |
| firma_supervisor | VARBINARY(1024) | Sí | | Firma de la resolución |
| creada_en | TIMESTAMP(6) | No | | Alta |
| resuelta_en | TIMESTAMP(6) | Sí | | Resolución |

### tokens_revocados

| Columna | Tipo | Nulo | Llave | Contenido |
|---|---|---|---|---|
| token_id | BINARY(16) | No | PK | Identificador del token |
| vence_en | TIMESTAMP(6) | No | | Expiración |
| revocado_en | TIMESTAMP(6) | No | | Cierre de sesión |

### bitacora_seguridad

| Columna | Tipo | Nulo | Llave | Contenido |
|---|---|---|---|---|
| secuencia | BIGINT UNSIGNED | No | PK | Orden del evento |
| evento_en | TIMESTAMP(6) | No | | Momento |
| actor_id | BIGINT UNSIGNED | Sí | FK | Usuario |
| tipo | VARCHAR(48) | No | | Clase de evento |
| resultado | VARCHAR(24) | No | | Resultado |
| referencia | BINARY(16) | Sí | | Objeto relacionado |
| hash_anterior | BINARY(32) | No | | Enlace de la cadena |
| hash_evento | BINARY(32) | No | UK | Huella del evento |

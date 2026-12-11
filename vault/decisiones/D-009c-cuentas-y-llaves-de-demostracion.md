---
tipo: decision
id: D-009c
fecha: 2026-12-10
autor: heyo
estado: aprobada
tema: datos
---

# D-009c · Cuentas y llaves de demostración

## Contexto

El script de la base solo inserta roles, así que nadie podía iniciar sesión (RF-01).

## Propuesta

- `core.demo.GeneradorDemo` crea tres cuentas sintéticas, llaves PKCS#12, semillas MFA y un archivo de entorno por programa, en una carpeta fuera del repositorio. No sobrescribe.
- Produce `alta-usuarios.sql`; lo ejecuta la persona con la cuenta administradora, porque la cuenta de la aplicación no puede insertar usuarios.
- El mismo comando muestra el PIN vigente. Las llaves quedan en texto en disco: es solo para demostración.

## Atribución

heyo pidió el alta de cuentas el 2026-12-10. Toca el módulo Core; el 2026-12-11 heyo registró que Uri Abdiel confirmó subirlo ahí.

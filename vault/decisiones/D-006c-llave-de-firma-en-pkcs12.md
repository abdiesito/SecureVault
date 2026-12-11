---
tipo: decision
id: D-006c
fecha: 2026-12-10
autor: heyo
estado: propuesta
tema: cliente
---

# D-006c · Llave de firma en PKCS12

## Contexto

RF-01 pide gestionar las llaves locales en JavaFX. RF-02 y RF-04 firman con la privada de cada persona.

## Propuesta

Cada persona elige su archivo PKCS#12 y captura la contraseña con el teclado virtual. La privada vive en memoria hasta cerrar sesión. El archivo se genera con `keytool` y queda fuera del repositorio. Se usa el formato estándar de Java.

## Consecuencias

La clave pública correspondiente debe registrarse en `usuarios`. El aprovisionamiento de cuentas sigue pendiente. Falta la confirmación de heyo.

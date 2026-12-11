---
tipo: decision
id: D-008c
fecha: 2026-12-10
autor: heyo
estado: aprobada
tema: datos
---

# D-008c · Datos personales de los usuarios

## Contexto

`usuarios` solo guardaba el nombre de acceso, sin datos de la persona.

## Propuesta

Agregar `nombre`, `apellido_paterno`, `apellido_materno` (opcional) y `correo` (único). Se guardan sin cifrar. Detalle en [[modelo-de-datos]].

## Consecuencias

Una base ya creada no recibe las columnas con `CREATE TABLE IF NOT EXISTS`. El protocolo y el Cliente aún no muestran estos datos.

## Atribución

heyo pidió nombre y apellidos el 2026-12-10. El correo, las longitudes y guardarlos sin cifrar quedan por confirmar.

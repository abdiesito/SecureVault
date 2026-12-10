---
tipo: decision
id: D-004b
fecha: 2026-12-09
autor: comp2
estado: propuesta
tema: proxy
---

# D-004b · Paginar las consultas con respuestas grandes

## Contexto

Los listados de órdenes o bitácora pueden superar el límite documentado en [[contratos-proxy-fase-4]]. Consola responde con un error cifrado en ese caso.

## Propuesta

Acordar paginación entre Core y Cliente. El contrato debe mantener cada respuesta dentro del tamaño permitido después de cifrar y codificar.

## Consecuencias

Requiere coordinar el formato y las pruebas con los responsables de Core y Cliente. Consola conserva su límite actual.

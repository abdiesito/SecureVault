---
tipo: decision
id: D-001a
fecha: 2026-12-09
autor: abdi
estado: propuesta
tema: arquitectura
---

# D-001a · Extracción módulo protocolo compartido

## Contexto

El PDF del Mtro. Ramón Gómez Romero (pp. 2–3) exige cuatro capas aisladas. Los tres nodos Java necesitan interpretar los mismos contratos y usar las mismas representaciones criptográficas.

## Justificación

`SecureVault-Protocolo` es un JAR interno del reactor Maven. Cliente, Consola y Core lo incorporan como dependencia para contratos versionados, codificación canónica y primitivas criptográficas. Los vectores de prueba de compatibilidad vivirán con la biblioteca.

## Consecuencias

La ruta de despliegue sigue siendo Cliente → Proxy → Core → MySQL. El JAR carece de proceso propio, sockets de escucha y acceso JDBC. Cada nodo conserva la validación de su frontera y solo recibe las claves necesarias para su papel.

## Atribución

Uri Abdiel solicitó documentar el módulo que ya existe en Maven. Codex propuso el reparto interno de responsabilidades. Estado pendiente de confirmación explícita.

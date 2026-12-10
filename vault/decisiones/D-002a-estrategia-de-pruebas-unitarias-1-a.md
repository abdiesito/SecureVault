---
tipo: decision
id: D-002a
fecha: 2026-12-09
autor: abdi
estado: decidida
tema: arquitectura
---

# D-002a · Estrategia de pruebas unitarias 1 a 1 por clase

## Decisión

Uri Abdiel (`abdi`) aprobó el 2026-12-09 la convención obligatoria de pruebas unitarias 1 a 1 para todo el monorepo SecureVault.

Cada archivo de producción `NombreClase.java` bajo `src/main/java` debe contar con un `NombreClaseTest.java` dedicado, bajo `src/test/java` del mismo módulo y en el mismo paquete Java. Cada clase de prueba tiene una sola clase de producción como sujeto. Se prohíben las suites monolíticas que agrupen casos unitarios de varias clases.

## Aplicación en TDD

Escribir el test dedicado y comprobar el rojo antes de introducir el comportamiento nuevo. Durante una refactorización, partir de la suite verde y conservar casos, aserciones y datos de prueba. Las dependencias y fixtures pueden apoyar el escenario del sujeto en prueba.

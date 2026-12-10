---
verificado: 2026-12-09
contra: ProyectoFinal.pdf pp. 2–3, POM, clases de entrada existentes y database/securevault.sql
---

# Sistemas

Ruta física exclusiva Cliente JavaFX → Proxy de aplicación → Core → MySQL. Consultar [[mapa-sistema]] para el inventario y [[valores]] para la configuración extraída.

## SecureVault-Cliente

Comp3 (autor C) recibe el módulo base. `MainCliente` abre una ventana JavaFX de demostración. Quedan por integrar inicio de sesión, teclado virtual, llaves locales y las pantallas de operador, supervisor y auditor.

## SecureVault-Consola

Comp2 (autor B) recibe el módulo revertido a su estado base. `MainProxy` imprime un mensaje de arranque. El listener en 8443, el límite de tasa y el reenvío M2M quedan pendientes. [[contratos-proxy-fase-4]] conserva la referencia de la implementación revertida.

## SecureVault-Core

`MainCore` configura el listener de loopback en 9443. El Core autentica el enlace M2M, aplica las políticas de dominio y persiste por JDBC con cifrado de los campos de orden y bitácora encadenada. Los acuerdos de integración están en [[contratos-core-fase-3]].

## SecureVault-Protocolo

El JAR interno contiene las primitivas de dominio, los objetos de memoria de un solo uso, los DTOs y los servicios de cifrado híbrido, HMAC M2M, firma RSA, JWT y verificación de la cadena de bitácora. Core ya usa los contratos y servicios compartidos. Queda pendiente su integración con Consola y Cliente. Su propósito y límites están en D-001a.

## MySQL

El script declara el catálogo `roles`, las cuentas `usuarios`, las órdenes `ordenes`, las revocaciones `tokens_revocados` y la cadena `bitacora_seguridad`. El script inicializa los tres roles. Core utiliza JDBC con la cuenta de permisos granulares. El aprovisionamiento de cuentas operativas queda pendiente.

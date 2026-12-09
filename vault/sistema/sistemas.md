---
verificado: 2026-12-09
contra: ProyectoFinal.pdf pp. 2–3, POM, clases de entrada existentes y database/securevault.sql
---

# Sistemas

Ruta física exclusiva Cliente JavaFX → Proxy de aplicación → Core → MySQL. Consultar [[mapa-sistema]] para el inventario y [[valores]] para la configuración extraída.

## SecureVault-Cliente

`MainCliente` abre una ventana JavaFX de demostración. Aquí se integrarán inicio de sesión, teclado virtual, llaves locales y las pantallas de operador, supervisor y auditor.

## SecureVault-Consola

`MainProxy` escribe un mensaje de arranque. El nodo recibirá tramas del cliente, aplicará cuotas y reenvío autenticado al Core.

## SecureVault-Core

`MainCore` escribe un mensaje de arranque. El nodo validará la frontera M2M y aplicará las políticas de dominio antes de persistir por JDBC.

## SecureVault-Protocolo

JAR interno previsto para contratos, primitivas y criptografía compartida. El POM existe. Su propósito y límites están en D-001a.

## MySQL

El script declara el catálogo `roles`, las cuentas `usuarios`, las órdenes `ordenes`, las revocaciones `tokens_revocados` y la cadena `bitacora_seguridad`. El script inicializa los tres roles. El alta de usuarios y la integración JDBC son trabajo de implementación.

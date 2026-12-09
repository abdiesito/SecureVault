---
generado: sí
huella: 92eb090fa4e05a1f1e076bf106cfabab39c68c3b820cf8ab2f795156de563d49 / módulos=4 / paquetes=3 / tipos públicos=3 / tablas=5
---

# Mapa del sistema

## Módulos Maven

### SecureVault-Protocolo

Dependencias directas declaradas en el módulo.
- `com.google.code.gson:gson`
- `junit:junit`

Fuentes Java y tipos públicos.
- Sin fuentes Java.

### SecureVault-Core

Dependencias directas declaradas en el módulo.
- `com.mysql:mysql-connector-j`
- `mx.uv.fei.securevault:SecureVault-Protocolo`

Fuentes Java y tipos públicos.
- main · `mx.uv.fei.securevault.core` · `MainCore` · `SecureVault-Core/src/main/java/mx/uv/fei/securevault/core/MainCore.java`

### SecureVault-Consola

Dependencias directas declaradas en el módulo.
- `mx.uv.fei.securevault:SecureVault-Protocolo`

Fuentes Java y tipos públicos.
- main · `mx.uv.fei.securevault.consola` · `MainProxy` · `SecureVault-Consola/src/main/java/mx/uv/fei/securevault/consola/MainProxy.java`

### SecureVault-Cliente

Dependencias directas declaradas en el módulo.
- `mx.uv.fei.securevault:SecureVault-Protocolo`

Fuentes Java y tipos públicos.
- main · `mx.uv.fei.securevault.cliente` · `MainCliente` · `SecureVault-Cliente/src/main/java/mx/uv/fei/securevault/cliente/MainCliente.java`

## Tablas SQL

- `bitacora_seguridad`
- `ordenes`
- `roles`
- `tokens_revocados`
- `usuarios`

---
verificado: 2026-12-09
contra: ProyectoFinal.pdf pp. 2–3, POM, clases de entrada existentes y database/securevault.sql
---

# Sistemas

Ruta física exclusiva Cliente JavaFX → Proxy de aplicación → Core → MySQL. Consultar [[mapa-sistema]] para el inventario y [[valores]] para la configuración extraída.

## SecureVault-Cliente

heyo (autor C). Modelo-Vista-Controlador según D-005c (RF-01 a RF-05, CU-01 a CU-06).

- Nombres según D-007c.
- `cliente.modelo.servicio`: `ComunicacionProxyService` (único destino de red, [[contratos-proxy-fase-4]]), `AutenticacionService`, `OrdenService` y `AuditoriaService`. `modelo.pojo`: `Sesion`, `Orden` y `RespaldoDocumento`.
- `cliente.utilidades`: teclas, llaves, sobres para el Core ([[contratos-core-fase-3]]) y diálogos.
- Vista: un FXML por función (inicio de sesión, cierre de sesión, carga de llave, registro, autorización y auditoría), `estilosSecureVault.css` y `TecladoVirtual`.
- `cliente.controlador`: `Navegador` elige la pantalla por rol y cada `…FXMLController` delega en el modelo. El rol del token solo elige la vista; el Core autoriza.
- Configuración: `SECUREVAULT_CLIENT_PROXY_PUBLIC_KEY` y `SECUREVAULT_CLIENT_CORE_LOGIN_PUBLIC_KEY` (X.509 DER Base64); `SECUREVAULT_CLIENT_PROXY_HOST` (127.0.0.1) y `SECUREVAULT_CLIENT_PROXY_PORT` (8443).
- El respaldo admite 32 KiB y el detalle de una orden se pide al seleccionarla, por los límites del Proxy. La llave de firma sigue D-006c, aún propuesta.

## SecureVault-Consola

`MainProxy` carga la configuración de entorno con `ConfiguracionProxy` y arranca `ServidorProxyTcp`. El listener usa `LimitadorTasaIp` y `LectorTramaAcotada` para limitar admisión, tamaño y tiempo de lectura. `PuenteProxyCore` descifra la petición, firma su reenvío y cifra la respuesta después de verificar su autenticidad y correlación. Los valores y el formato de despliegue están en [[contratos-proxy-fase-4]].

## SecureVault-Core

`MainCore` configura el listener de loopback en 9443. El Core autentica el enlace M2M, aplica las políticas de dominio y persiste por JDBC con cifrado de los campos de orden y bitácora encadenada. Los acuerdos de integración están en [[contratos-core-fase-3]]. `core.demo.GeneradorDemo` prepara datos de demostración (D-009c).

## SecureVault-Protocolo

El JAR interno contiene las primitivas de dominio, los objetos de memoria de un solo uso, los DTOs y los servicios de cifrado híbrido, HMAC M2M, firma RSA, JWT y verificación de la cadena de bitácora. Consola y Core ya usan los contratos y servicios compartidos. Queda pendiente su integración con el cliente JavaFX funcional. Su propósito y límites están en D-001a.

## MySQL

Modelo entidad-relación y relacional en [[modelo-de-datos]].

El script declara el catálogo `roles`, las cuentas `usuarios`, las órdenes `ordenes`, las revocaciones `tokens_revocados` y la cadena `bitacora_seguridad`. El script inicializa los tres roles. Core utiliza JDBC con la cuenta de permisos granulares. Las cuentas de demostración se generan según D-009c; el aprovisionamiento operativo queda pendiente.

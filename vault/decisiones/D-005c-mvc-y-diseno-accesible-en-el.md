---
tipo: decision
id: D-005c
fecha: 2026-12-10
autor: heyo
estado: aprobada
tema: cliente
---

# D-005c · MVC y diseño accesible en el Cliente

## Contexto

SecureVault-Cliente debe cubrir RF-01 a RF-05 y CU-01 a CU-06 con pantallas por rol.

## Propuesta

- Modelo-Vista-Controlador. `cliente.modelo` contiene reglas, sesión y red sin JavaFX. La vista son archivos FXML y una hoja de estilo. `cliente.controlador` une ambos.
- Estilo minimalista: una tarea principal por pantalla, sin adornos y con la misma disposición en todos los roles.
- Heurísticas de Nielsen: estado visible durante cada operación, lenguaje del usuario, cancelar y borrar siempre disponibles, prevención de errores, confirmación antes de autorizar o rechazar y mensajes que dicen cómo corregir.
- WCAG 2.1 AA: contraste de 4,5:1 en texto y 3:1 en controles, operación completa por teclado, foco visible, etiqueta en cada campo y errores en texto además de color.
- El PIN y la contraseña se capturan con teclas virtuales (RNF-06), que también se activan con Tab y Espacio.

## Consecuencias

Cada controlador y clase de modelo tiene su prueba (D-002a). El cumplimiento de contraste y teclado se comprueba en pruebas; la revisión con lector de pantalla queda por hacer.

## Atribución

heyo pidió y aprobó la decisión el 2026-12-10.

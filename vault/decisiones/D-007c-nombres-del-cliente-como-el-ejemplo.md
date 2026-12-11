---
tipo: decision
id: D-007c
fecha: 2026-12-10
autor: heyo
estado: aprobada
tema: cliente
---

# D-007c · Nombres del Cliente como el ejemplo

## Contexto

El curso usa el proyecto de ejemplo JavaFXNoRepudio. Nombres como `encabezado.fxml` no decían qué hacía cada archivo.

## Propuesta

- FXML con nombre de la función y sufijo `FXML` (`InicioSesionFXML.fxml`). Su controlador agrega `Controller`.
- Paquetes `controlador`, `modelo.pojo`, `modelo.servicio`, `utilidades` y `vista`. Servicios con sufijo `Service`.
- Controladores con `Initializable`, controles con prefijo (`txt`, `tf`, `lbl`, `btn`, `lv`, `vb`, `tv` para el teclado virtual) y métodos `handleBtn…`.

## Consecuencias

Complementa a D-005c. Las pruebas 1:1 (D-002a) se renombran junto con su clase.

## Atribución

heyo pidió y aprobó la convención el 2026-12-10.

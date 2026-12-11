---
tipo: pregunta
id: Q-01c
fecha: 2026-12-10
autor: heyo
estado: abierta
grupo: alcance
---

# Q-01c · Clave publica del operador en CU-03

## Pregunta

Para abdi. ¿Cómo obtiene el Cliente del supervisor la clave pública del operador para comprobar la firma que pide CU-03?

## Evidencia

- `ManejadorPeticionProxy.listar` entrega la orden con `firma` y sin clave pública.
- `AccionProtocolo` no tiene una acción para consultarla.
- Mientras tanto la pantalla indica que la firma la verificó el servidor (`ServicioOrdenes.consultar` del Core).

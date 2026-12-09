# Herramientas de la bóveda

Ejecuta los scripts con Python 3 estándar. Las rutas siguientes parten de la raíz del repositorio.

| Acción | Comando |
|---|---|
| Revisar la sesión | `python3 vault/herramientas/ver.py inicio` |
| Consultar decisiones, preguntas o tareas | `python3 vault/herramientas/ver.py decisiones D-001a` |
| Abrir una propuesta | `python3 vault/herramientas/nuevo.py decision "Título" --tema arquitectura` |
| Abrir la bitácora del día | `python3 vault/herramientas/nuevo.py bitacora` |
| Regenerar inventario | `python3 vault/herramientas/mapa_java.py` |
| Comprobar el inventario sin escribir | `python3 vault/herramientas/mapa_java.py --comprobar` |
| Verificar todo | `python3 vault/herramientas/verificar.py` |

`nuevo.py` acepta `--autor` y `--fecha AAAA-MM-DD`. Configura `.autor` según [[AUTORES]]. Las citas de configuración usan el formato `config.<clave>`, con claves disponibles en [[valores]].

Para transferir una nota generada por diferencias, en el destino guarda la salida de `parche.py base mapa` como base. En la copia con el código actualizado, usa `parche.py generar mapa base.txt` y guarda su salida. En el destino ejecuta `parche.py aplicar mapa parche.txt`. Usa `valores` para la otra nota. La base y el resultado se validan contra sus huellas antes de escribir.

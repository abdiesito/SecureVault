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

En Windows PowerShell 5.1, usa estos comandos desde la raíz de cada copia. `cmd.exe` redirige directamente la salida UTF-8 sin BOM de Python a los archivos. La redirección de PowerShell 5.1 escribe UTF-16LE con BOM.

```powershell
# En el destino, crea base.txt y llévalo a la copia actualizada.
cmd.exe /d /c 'py -3 -X utf8 vault\herramientas\parche.py base mapa > base.txt'

# En la copia actualizada, crea parche.txt y llévalo al destino.
cmd.exe /d /c 'py -3 -X utf8 vault\herramientas\parche.py generar mapa base.txt > parche.txt'

# En el destino, aplica el parche.
py -3 -X utf8 vault\herramientas\parche.py aplicar mapa parche.txt
```

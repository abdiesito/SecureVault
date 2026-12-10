"""Formato y acceso común a los registros del vault."""
import re
import unicodedata
from fnmatch import fnmatchcase
from pathlib import Path

VAULT = Path(__file__).resolve().parents[1]
ROOT = VAULT.parent
TIPOS = {
    "decision": ("D", "decisiones", 3, "tema", "propuesta"),
    "pregunta": ("Q", "pendientes/preguntas", 2, "grupo", "abierta"),
    "tarea": ("T", "pendientes/tareas", 2, "grupo", "pendiente"),
}
COLECCIONES = {"decisiones": "decision", "preguntas": "pregunta", "tareas": "tarea"}
ID = r"(?:D-\d{3,}|[QT]-\d{2,})[a-z]"


def leer(ruta):
    return ruta.read_text(encoding="utf-8")


def buscar_archivos(directorio, patron, *, recursivo=False):
    """Selecciona archivos por nombre con la misma distinción de mayúsculas en todos los sistemas."""
    buscar = directorio.rglob if recursivo else directorio.glob
    return (ruta for ruta in buscar(patron) if fnmatchcase(ruta.name, patron) and ruta.is_file())


def encabezado(contenido):
    lineas = contenido.splitlines()
    if not lineas or lineas[0] != "---" or "---" not in lineas[1:]:
        raise ValueError("encabezado incompleto")
    fin = lineas.index("---", 1)
    campos = {}
    for linea in lineas[1:fin]:
        clave, separador, valor = linea.partition(": ")
        if not separador or clave in campos or not valor.strip():
            raise ValueError(f"campo inválido: {linea}")
        campos[clave] = valor.strip()
    return campos, lineas[fin + 1:]


def autores():
    resultado = {}
    letras = set()
    for linea in leer(VAULT / "AUTORES.md").splitlines():
        if not linea.startswith("|"):
            continue
        celdas = [celda.strip() for celda in linea.strip("|").split("|")]
        if celdas[0] in {"clave", "---"}:
            continue
        if len(celdas) != 5 or not all(celdas):
            raise ValueError("fila incompleta en AUTORES.md")
        clave, letra = celdas[:2]
        if not re.fullmatch(r"[a-z][a-z0-9_-]*", clave) or not re.fullmatch("[a-z]", letra):
            raise ValueError(f"autor o letra inválidos: {clave}/{letra}")
        if clave in resultado or letra in letras:
            raise ValueError(f"autor o letra repetidos: {clave}/{letra}")
        resultado[clave] = letra
        letras.add(letra)
    if not resultado:
        raise ValueError("AUTORES.md no contiene autores")
    return resultado


def autor_local(explicito=None):
    ruta = VAULT / ".autor"
    clave = explicito or (leer(ruta).strip() if ruta.is_file() else "")
    if clave not in autores():
        raise ValueError("Consulta a la persona por su clave en AUTORES.md y configura vault/.autor o --autor.")
    return clave


def slugify(titulo):
    ascii_titulo = unicodedata.normalize("NFKD", titulo).encode("ascii", "ignore").decode()
    return "-".join(re.findall(r"[a-z0-9]+", ascii_titulo.lower())[:6])


def rutas(tipo):
    prefijo, carpeta, *_ = TIPOS[tipo]
    return sorted(buscar_archivos(VAULT / carpeta, f"{prefijo}-*.md"))


def cargar(tipo):
    registros = [(ruta, encabezado(leer(ruta))[0]) for ruta in rutas(tipo)]
    return sorted(registros, key=lambda registro: (int(registro[1]["id"][2:-1]), registro[1]["id"][-1]))


def next_identifier(tipo, autor):
    prefijo, _, digitos, *_ = TIPOS[tipo]
    numeros = [int(campos["id"][2:-1]) for _, campos in cargar(tipo)]
    # Las bitácoras conservan los ID de preguntas y tareas cerradas.
    for ruta in buscar_archivos(VAULT / "bitacora", "*.md"):
        numeros.extend(int(numero) for numero in re.findall(
            rf"\b{prefijo}-(\d{{{digitos},}})[a-z]\b", leer(ruta)
        ))
    return f"{prefijo}-{max(numeros, default=0) + 1:0{digitos}d}{autores()[autor]}"

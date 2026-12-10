"""Valida referencias, registros e inventario de SecureVault."""
import hashlib
import re
import sys
import xml.etree.ElementTree as ET
from datetime import date
from pathlib import Path

from mapa_java import inventario, notas
from registros import ID, TIPOS, VAULT, autores, buscar_archivos, encabezado, leer, slugify

OBLIGATORIAS = {
    "CLAUDE.md", "ESTADO.md", "AUTORES.md", "archivo/MANIFIESTO.md",
    "decisiones/REGISTRO.md", "pendientes/preguntas/PREGUNTAS.md",
    "pendientes/tareas/TAREAS.md", "dominio/requisitos-y-tacticas.md",
    "dominio/modelo-dominio-y-contratos.md", "sistema/sistemas.md",
    "sistema/mapa-sistema.md", "sistema/valores.md", "herramientas/LEEME.md",
}
LIMITES = {"CLAUDE.md": 79, "ESTADO.md": 40}
GUIAS = {"REGISTRO.md", "PREGUNTAS.md", "TAREAS.md"}
ESTADOS = {
    "decision": r"propuesta|aprobada|decidida|reemplazada por D-\d{3,}[a-z]",
    "pregunta": r"abierta",
    "tarea": r"pendiente|en curso",
}
CITA = re.compile(rf"(?<![\w-]){ID}\b")
WIKI = re.compile(r"\[\[([^\]\n]+)\]\]")
CONFIG = re.compile(r"`config\.([\w.:-]+)`")


def fecha_iso(valor):
    return date.fromisoformat(valor).isoformat() == valor


def validar_registro(ruta, tipo, contenido, equipo):
    prefijo, _, digitos, campo_grupo, _ = TIPOS[tipo]
    campos, cuerpo = encabezado(contenido)
    if set(campos) != {"tipo", "id", "fecha", "autor", "estado", campo_grupo}:
        raise ValueError("campos de registro incorrectos")
    if campos["tipo"] != tipo or not fecha_iso(campos["fecha"]):
        raise ValueError("tipo o fecha inválidos")
    identificador = campos["id"]
    match = re.fullmatch(rf"{prefijo}-(\d{{{digitos},}})([a-z])", identificador)
    if not match or match[2] != equipo.get(campos["autor"]):
        raise ValueError("identificador inválido o letra ajena al autor")
    numero = int(match[1])
    if numero == 0 or match[1] != f"{numero:0{digitos}d}":
        raise ValueError("número de registro no canónico")
    titulo = next((linea for linea in cuerpo if linea.strip()), "")
    match_titulo = re.fullmatch(rf"# {identificador} · (.+)", titulo)
    if not match_titulo or len(cuerpo) >= 30:
        raise ValueError("título inválido o cuerpo de registro demasiado largo")
    slug = slugify(match_titulo[1])
    if not slug or ruta.name != f"{identificador}-{slug}.md":
        raise ValueError("nombre de registro incorrecto")
    if not re.fullmatch(ESTADOS[tipo], campos["estado"]):
        raise ValueError("estado de registro inválido")
    if campos["estado"] == f"reemplazada por {identificador}":
        raise ValueError("una decisión no puede reemplazarse a sí misma")
    return identificador


def validar_bitacora(ruta, contenido, equipo):
    match = re.fullmatch(r"(\d{4}-\d{2}-\d{2})-(.+)\.md", ruta.name)
    if not match or not fecha_iso(match[1]) or match[2] not in equipo:
        raise ValueError("nombre de bitácora o autor inválido")
    if len(contenido.splitlines()) > 40:
        raise ValueError("bitácora de más de 40 líneas")


def validar_referencia(contenido):
    campos, _ = encabezado(contenido)
    fecha, _, contexto = campos.get("verificado", "").partition(" ")
    if not fecha_iso(fecha) or not (contexto.strip() or campos.get("contra")):
        raise ValueError("indica verificado y la fuente de verificación")


def validar_archivo(errores):
    directorio = VAULT / "archivo"
    manifiesto = directorio / "MANIFIESTO.md"
    declarados = {}
    for linea in leer(manifiesto).splitlines():
        if not linea.startswith("|"):
            continue
        celdas = [celda.strip() for celda in linea.strip("|").split("|")]
        if celdas[0] in {"Archivo", "---"}:
            continue
        if len(celdas) != 3 or not re.fullmatch("[0-9a-f]{64}", celdas[1]) or not celdas[2]:
            errores.append(f"{manifiesto.name}: fila inválida {linea}")
            continue
        nombre, huella, _ = celdas
        if nombre in declarados:
            errores.append(f"{manifiesto.name}: entrada duplicada {nombre}")
        declarados[nombre] = huella
    reales = {
        ruta.relative_to(directorio).as_posix(): ruta
        for ruta in directorio.rglob("*")
        if ruta.is_file() and ruta != manifiesto and ruta.name != ".DS_Store"
    }
    if not reales:
        errores.append("archivo/: falta el documento de origen")
    for nombre in sorted(set(reales) ^ set(declarados)):
        errores.append(f"{manifiesto.name}: entrada ausente o sobrante {nombre}")
    for nombre in sorted(set(reales) & set(declarados)):
        if hashlib.sha256(reales[nombre].read_bytes()).hexdigest() != declarados[nombre]:
            errores.append(f"archivo/{nombre}: SHA-256 distinta del manifiesto")


def validar_inventario(errores):
    datos = inventario()
    for ruta, esperada in notas(datos).items():
        if not ruta.is_file() or leer(ruta) != esperada:
            errores.append(f"{ruta.relative_to(VAULT)}: regenerar con mapa_java.py")
    _, modulos, tablas, config = datos
    sistemas = leer(VAULT / "sistema/sistemas.md")
    fichas = set(re.findall(r"^## (.+)$", sistemas, re.M))
    for modulo in sorted(set(modulos) - fichas):
        errores.append(f"sistemas.md: falta ficha de {modulo}")
    for tabla in tablas:
        if f"`{tabla}`" not in sistemas:
            errores.append(f"sistemas.md: falta la tabla {tabla}")
    return config


def validar_trazabilidad(contenido, errores):
    bloques = {
        "Requisitos funcionales": ("RF", 8),
        "Requisitos no funcionales": ("RNF", 10),
        "Casos de uso": ("CU", 6),
    }
    secciones = dict(re.findall(r"^## ([^\n]+)\n([\s\S]*?)(?=^## |\Z)", contenido, re.M))
    for seccion, (prefijo, cantidad) in bloques.items():
        esperados = [f"{prefijo}-{numero:02d}" for numero in range(1, cantidad + 1)]
        filas = sorted(re.findall(rf"^\| ({prefijo}-\d+) \|", secciones.get(seccion, ""), re.M))
        if filas != esperados:
            errores.append(f"requisitos-y-tacticas.md: IDs incompletos o repetidos en {seccion}")
        if prefijo != "CU":
            matriz = secciones.get("Matriz de trazabilidad", "")
            trazados = re.findall(
                rf"^\| ({prefijo}-\d+) \|[^\n|]+\|[^\n|]+\|[^\n|]*\b\w+(?:Test|IT)\b[^\n|]*\|$",
                matriz, re.M,
            )
            if sorted(trazados) != esperados:
                errores.append(f"requisitos-y-tacticas.md: cobertura TDD incompleta para {prefijo}")


def validar_enlaces(ruta, contenido, disponibles, registros, config, errores):
    for enlace in WIKI.findall(contenido):
        destino = enlace.split("|", 1)[0].split("#", 1)[0].strip()
        if not destino:
            continue
        clave = destino.removesuffix(".md").casefold()
        if clave not in disponibles and destino not in registros:
            errores.append(f"{ruta}: enlace wiki roto [[{enlace}]]")
    for coincidencia in CITA.finditer(contenido):
        identificador = coincidencia[0]
        en_bitacora = ruta.parts[0] == "bitacora"
        if identificador not in registros and not (en_bitacora and identificador[0] in "QT"):
            errores.append(f"{ruta}: cita a registro inexistente {identificador}")
    for clave in sorted(set(CONFIG.findall(contenido)) - config.keys()):
        errores.append(f"{ruta}: clave de configuración inexistente {clave}")


def verificar():
    errores = []
    contenidos = {
        ruta.relative_to(VAULT): leer(ruta)
        for ruta in sorted(buscar_archivos(VAULT, "*.md", recursivo=True))
        if not any(parte.startswith(".") for parte in ruta.relative_to(VAULT).parts)
    }
    for nombre in sorted(OBLIGATORIAS - {ruta.as_posix() for ruta in contenidos}):
        errores.append(f"Falta {nombre}")
    equipo = autores()
    registros = set()
    nombres = set()
    disponibles = set()
    carpetas = {carpeta: tipo for tipo, (_, carpeta, *_) in TIPOS.items()}
    for ruta, contenido in contenidos.items():
        nombre = ruta.stem.casefold()
        if nombre in nombres:
            errores.append(f"{ruta}: nombre de nota repetido")
        nombres.add(nombre)
        disponibles.update((nombre, ruta.with_suffix("").as_posix().casefold()))
        if re.search(r"^(?:<{7}|={7}|>{7}|\|{7})(?:\s|$)", contenido, re.M):
            errores.append(f"{ruta}: marcador de conflicto Git")
        if len(contenido.splitlines()) > LIMITES.get(ruta.as_posix(), float("inf")):
            errores.append(f"{ruta}: excede el límite de líneas")
        try:
            carpeta = ruta.parent.as_posix()
            if carpeta in carpetas and ruta.name not in GUIAS:
                identificador = validar_registro(ruta, carpetas[carpeta], contenido, equipo)
                if identificador in registros:
                    errores.append(f"{ruta}: ID duplicado {identificador}")
                registros.add(identificador)
            if ruta.parts[0] == "bitacora":
                validar_bitacora(ruta, contenido, equipo)
            if ruta.parts[0] == "dominio" or ruta.as_posix() == "sistema/sistemas.md":
                validar_referencia(contenido)
        except ValueError as error:
            errores.append(f"{ruta}: {error}")
    validar_archivo(errores)
    config = validar_inventario(errores)
    validar_trazabilidad(contenidos.get(Path("dominio/requisitos-y-tacticas.md"), ""), errores)
    for ruta, contenido in contenidos.items():
        validar_enlaces(ruta, contenido, disponibles, registros, config, errores)
    return errores


def main():
    try:
        errores = verificar()
    except (OSError, ValueError, KeyError, TypeError, AttributeError, IndexError, ET.ParseError) as error:
        errores = [str(error)]
    if errores:
        for error in errores:
            print(f"ERROR: {error}", file=sys.stderr)
        return 1
    print("OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())

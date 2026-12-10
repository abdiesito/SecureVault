"""Genera el inventario real de Maven, Java y MySQL."""
import argparse
import hashlib
import re
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

from registros import ROOT, VAULT, buscar_archivos, leer

NAMESPACE = {"m": "http://maven.apache.org/POM/4.0.0"}
SQL = ROOT / "database/securevault.sql"
MAPA = VAULT / "sistema/mapa-sistema.md"
VALORES = VAULT / "sistema/valores.md"
JAVA_LITERALES = re.compile(r'//[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'')
TIPO_PUBLICO = re.compile(
    r"\bpublic\s+(?:(?:abstract|final|static|strictfp)\s+)*"
    r"(?:class|interface|enum|@interface)\s+(\w+)"
)
TABLA = re.compile(r"\bCREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?`?([\w]+)`?", re.I)


def elementos(pom, consulta):
    return pom.findall(consulta, NAMESPACE)


def valor(pom, clave):
    return pom.findtext(f"m:{clave}", default="", namespaces=NAMESPACE).strip()


def orden(ruta):
    """Ordena por los bytes de la ruta relativa POSIX en cualquier sistema."""
    return ruta.relative_to(ROOT).as_posix().encode("utf-8")


def inventario():
    padre = ROOT / "pom.xml"
    pom = ET.parse(padre)
    archivos = {padre, SQL}
    modulos = {}
    paquetes = set()
    tipos = set()
    config = {}
    for prop in elementos(pom, "m:properties/*"):
        config[f"maven.{prop.tag.split('}')[-1]}"] = prop.text.strip()
    for dep in elementos(pom, "m:dependencyManagement/m:dependencies/m:dependency"):
        version = valor(dep, "version").replace("${project.version}", valor(pom, "version"))
        config[f"maven.{valor(dep, 'groupId')}:{valor(dep, 'artifactId')}"] = version
    for modulo in elementos(pom, "m:modules/m:module"):
        directorio = ROOT / modulo.text.strip()
        archivo_pom = directorio / "pom.xml"
        archivos.add(archivo_pom)
        proyecto = ET.parse(archivo_pom)
        nombre = valor(proyecto, "artifactId")
        dependencias = sorted(
            f"{valor(dep, 'groupId')}:{valor(dep, 'artifactId')}"
            for dep in elementos(proyecto, "m:dependencies/m:dependency")
        )
        fuentes = []
        for alcance in ("main", "test"):
            fuentes_java = buscar_archivos(directorio / f"src/{alcance}/java", "*.java", recursivo=True)
            for archivo in sorted(fuentes_java, key=orden):
                archivos.add(archivo)
                codigo = JAVA_LITERALES.sub(" ", leer(archivo))
                match = re.search(r"\bpackage\s+([\w.]+)\s*;", codigo)
                paquete = match[1] if match else "(sin paquete)"
                paquetes.add((nombre, alcance, paquete))
                publicos = TIPO_PUBLICO.findall(codigo)
                tipos.update((nombre, alcance, paquete, tipo) for tipo in publicos)
                fuentes.append((alcance, paquete, publicos, archivo.relative_to(ROOT).as_posix()))
        modulos[nombre] = (dependencias, fuentes)
    sql = re.sub(r"--[^\n]*|/\*[\s\S]*?\*/", "", leer(SQL))
    tablas = sorted(set(TABLA.findall(sql)))
    config["mysql.base"] = re.search(r"\bUSE\s+`?(\w+)`?\s*;", sql, re.I)[1]
    config["mysql.cuenta"] = re.search(r"\bCREATE USER IF NOT EXISTS ('[^']+'@'[^']+')", sql, re.I)[1]
    hash_sistema = hashlib.sha256()
    for archivo in sorted(archivos, key=orden):
        nombre = archivo.relative_to(ROOT).as_posix().encode()
        contenido = archivo.read_bytes().replace(b"\r\n", b"\n")
        hash_sistema.update(nombre + b"\0" + hashlib.sha256(contenido).digest())
    huella = (
        f"{hash_sistema.hexdigest()} / módulos={len(modulos)} / paquetes={len(paquetes)}"
        f" / tipos públicos={len(tipos)} / tablas={len(tablas)}"
    )
    return huella, modulos, tablas, config


def encabezado_generado(huella):
    return ["---", "generado: sí", f"huella: {huella}", "---", ""]


def notas(datos=None):
    huella, modulos, tablas, config = datos if datos is not None else inventario()
    mapa = encabezado_generado(huella) + ["# Mapa del sistema", "", "## Módulos Maven"]
    for nombre, (deps, fuentes) in modulos.items():
        mapa += ["", f"### {nombre}", "", "Dependencias directas declaradas en el módulo."]
        mapa += [f"- `{dep}`" for dep in deps] or ["- Sin dependencias directas."]
        mapa += ["", "Fuentes Java y tipos públicos."]
        for alcance, paquete, tipos, ruta in fuentes:
            publicos = ", ".join(f"`{tipo}`" for tipo in tipos) or "sin tipos públicos"
            mapa.append(f"- {alcance} · `{paquete}` · {publicos} · `{ruta}`")
        if not fuentes:
            mapa.append("- Sin fuentes Java.")
    mapa += ["", "## Tablas SQL", ""] + [f"- `{tabla}`" for tabla in tablas]
    valores = encabezado_generado(huella) + ["# Valores del sistema", "", "| Clave | Valor |", "|---|---|"]
    valores += [f"| `{clave}` | `{val}` |" for clave, val in sorted(config.items())]
    return {MAPA: "\n".join(mapa) + "\n", VALORES: "\n".join(valores) + "\n"}


def escribir_nota(ruta, contenido):
    ruta.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(
        mode="w", encoding="utf-8", newline="\n", dir=ruta.parent, delete=False
    ) as nota:
        temporal = Path(nota.name)
        nota.write(contenido)
    temporal.chmod(0o644)
    temporal.replace(ruta)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--comprobar", action="store_true", help="comprueba sin escribir")
    args = parser.parse_args()
    esperadas = notas()
    for ruta, contenido in esperadas.items():
        if ruta.is_file() and leer(ruta) == contenido:
            continue
        if args.comprobar:
            parser.exit(1, f"Desactualizado: {ruta.relative_to(ROOT)}\n")
        escribir_nota(ruta, contenido)
    print(next(linea for linea in esperadas[MAPA].splitlines() if linea.startswith("huella:")))


if __name__ == "__main__":
    main()

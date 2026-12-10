"""Consulta índices derivados sin crear archivos compartidos."""
import argparse
import re

from registros import COLECCIONES, VAULT, buscar_archivos, cargar, leer


def inicio():
    print("\n".join(leer(VAULT / "ESTADO.md").splitlines()[1:]).strip())
    mapa = leer(VAULT / "sistema/mapa-sistema.md")
    print("\n" + re.search(r"^huella: .+", mapa, re.MULTILINE).group())
    print("\n## Últimas bitácoras")
    for ruta in sorted(buscar_archivos(VAULT / "bitacora", "*.md"), reverse=True)[:3]:
        print(leer(ruta).strip())
    print("\n## Tareas de ahora")
    for ruta, campos in cargar("tarea"):
        if campos["grupo"] == "ahora":
            titulo = next(linea[2:] for linea in leer(ruta).splitlines() if linea.startswith("# "))
            print(f"- {titulo} ({campos['estado']})")
    print("\n## Preguntas por grupo")
    conteos = {}
    for _, campos in cargar("pregunta"):
        grupo = campos["grupo"]
        conteos[grupo] = conteos.get(grupo, 0) + 1
    for grupo, cantidad in sorted(conteos.items()):
        print(f"- {grupo}: {cantidad}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("vista", choices=["inicio", *COLECCIONES])
    parser.add_argument("filtro", nargs="?")
    args = parser.parse_args()
    try:
        if args.vista == "inicio":
            if args.filtro:
                parser.error("inicio no admite filtro")
            inicio()
            return
        filtro = (args.filtro or "").casefold()
        coincidencias = []
        for ruta, campos in cargar(COLECCIONES[args.vista]):
            contenido = leer(ruta)
            if filtro in contenido.casefold() or filtro in ruta.stem.casefold():
                coincidencias.append((campos, contenido))
        if not coincidencias:
            print("Sin coincidencias.")
        for campos, contenido in coincidencias:
            if len(coincidencias) <= 3:
                print(contenido.rstrip() + "\n")
            else:
                titulo = next(linea[2:] for linea in contenido.splitlines() if linea.startswith("# "))
                print(f"{titulo} ({campos['estado']})")
    except (OSError, ValueError, KeyError, AttributeError, StopIteration) as error:
        parser.exit(1, f"No se pudo leer la bóveda: {error}\n")


if __name__ == "__main__":
    main()

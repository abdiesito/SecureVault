"""Crea registros sin sobrescribir notas existentes."""
import argparse
from contextlib import contextmanager
from datetime import date

from registros import TIPOS, VAULT, autor_local, next_identifier, slugify

try:
    import fcntl
except ImportError:  # Windows
    fcntl = None
    import msvcrt

PLANTILLAS = {
    "decision": "## Contexto\n\n## Propuesta\n\n## Consecuencias\n",
    "pregunta": "## Pregunta\n\n## Evidencia\n",
    "tarea": "## Resultado esperado\n\n## Verificación\n",
}


@contextmanager
def bloqueado(ruta):
    """Mantiene un bloqueo exclusivo entre procesos."""
    with ruta.open("a") as archivo:
        if fcntl:
            fcntl.flock(archivo, fcntl.LOCK_EX)  # se libera al cerrar
            yield
            return
        # msvcrt bloquea bytes desde la posición actual.
        archivo.seek(0)
        msvcrt.locking(archivo.fileno(), msvcrt.LK_LOCK, 1)
        try:
            yield
        finally:
            archivo.seek(0)
            msvcrt.locking(archivo.fileno(), msvcrt.LK_UNLCK, 1)


def crear(args, autor, fecha):
    if args.tipo == "bitacora":
        if args.titulo or args.tema or args.grupo:
            raise ValueError("bitacora solo admite --autor y --fecha")
        ruta = VAULT / "bitacora" / f"{fecha}-{autor}.md"
        contenido = f"# {fecha} · {autor}\n\n## Trabajo y evidencia\n"
        if ruta.is_file():
            print(ruta.relative_to(VAULT))
            return
    else:
        _, carpeta, _, clave, estado = TIPOS[args.tipo]
        titulo = (args.titulo or "").strip()
        grupo = (getattr(args, clave) or "").strip()
        slug = slugify(titulo)
        if not slug or len(titulo.splitlines()) != 1 or not grupo or len(grupo.splitlines()) != 1:
            raise ValueError(f"indica un título válido y --{clave}")
        identificador = next_identifier(args.tipo, autor)
        ruta = VAULT / carpeta / f"{identificador}-{slug}.md"
        contenido = (
            f"---\ntipo: {args.tipo}\nid: {identificador}\nfecha: {fecha}\n"
            f"autor: {autor}\nestado: {estado}\n{clave}: {grupo}\n---\n\n"
            f"# {identificador} · {titulo}\n\n{PLANTILLAS[args.tipo]}"
        )
    ruta.parent.mkdir(parents=True, exist_ok=True)
    with ruta.open("x", encoding="utf-8", newline="\n") as nota:
        nota.write(contenido)
    print(ruta.relative_to(VAULT))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tipo", choices=[*TIPOS, "bitacora"])
    parser.add_argument("titulo", nargs="?")
    opciones = parser.add_mutually_exclusive_group()
    opciones.add_argument("--tema")
    opciones.add_argument("--grupo")
    parser.add_argument("--autor")
    parser.add_argument("--fecha", default=date.today().isoformat())
    args = parser.parse_args()
    try:
        autor = autor_local(args.autor)
        fecha = date.fromisoformat(args.fecha).isoformat()
        bloqueo = VAULT / "__pycache__" / "nuevo.lock"
        bloqueo.parent.mkdir(exist_ok=True)
        with bloqueado(bloqueo):
            crear(args, autor, fecha)
    except (OSError, ValueError, KeyError) as error:
        parser.exit(1, f"Error: {error}\n")


if __name__ == "__main__":
    main()

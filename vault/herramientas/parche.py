"""Transfiere el mapa o los valores mediante un parche de líneas con huellas."""
import argparse
import difflib
import hashlib
import re
from pathlib import Path

from mapa_java import MAPA, VALORES, escribir_nota, notas
from registros import leer

NOTAS = {"mapa": MAPA, "valores": VALORES}
SHA256 = re.compile("[0-9a-f]{64}")


def huella(texto):
    return hashlib.sha256(texto.encode("utf-8")).hexdigest()


def base(texto):
    return "\n".join([huella(texto), *(huella(linea) for linea in texto.split("\n"))])


def generar(desde, actual):
    anterior, *hashes = desde.splitlines()
    if not hashes or not all(SHA256.fullmatch(h) for h in [anterior, *hashes]):
        raise ValueError("base de huellas inválida")
    lineas = actual.split("\n")
    nuevo = [huella(linea) for linea in lineas]
    diff = difflib.SequenceMatcher(None, hashes, nuevo, autojunk=False)
    parche = [f"{anterior} {huella(actual)}"]
    for operacion, inicio, fin, nuevo_inicio, nuevo_fin in diff.get_opcodes():
        if operacion == "equal":
            parche.append(f"={inicio + 1}-{fin}")
        elif operacion in {"replace", "insert"}:
            parche.extend(f"+{linea}" for linea in lineas[nuevo_inicio:nuevo_fin])
    return "\n".join(parche)


def aplicar(original, parche):
    cabecera, *operaciones = parche.splitlines()
    origen, destino = cabecera.split()
    if origen != huella(original):
        raise ValueError("el parche no corresponde a la nota local")
    lineas = original.split("\n")
    resultado = []
    for linea in operaciones:
        if linea.startswith("+"):
            resultado.append(linea[1:])
            continue
        intervalo = re.fullmatch(r"=(\d+)-(\d+)", linea)
        if not intervalo:
            raise ValueError("operación de parche inválida")
        inicio, fin = map(int, intervalo.groups())
        if not 1 <= inicio <= fin <= len(lineas):
            raise ValueError("intervalo fuera de la nota base")
        resultado.extend(lineas[inicio - 1:fin])
    texto = "\n".join(resultado)
    if destino != huella(texto):
        raise ValueError("la nota reconstruida no coincide con la huella de destino")
    return texto


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("operacion", choices=("base", "generar", "aplicar"))
    parser.add_argument("nota", choices=NOTAS)
    parser.add_argument("archivo", nargs="?", type=Path)
    args = parser.parse_args()
    if (args.operacion == "base") != (args.archivo is None):
        parser.error("generar y aplicar requieren un archivo de entrada. base no requiere archivo.")
    ruta = NOTAS[args.nota]
    try:
        if args.operacion == "base":
            print(base(leer(ruta)))
        elif args.operacion == "generar":
            print(generar(leer(args.archivo), notas()[ruta]))
        else:
            escribir_nota(ruta, aplicar(leer(ruta), leer(args.archivo)))
            print(ruta)
    except (OSError, ValueError) as error:
        parser.exit(1, f"Error: {error}\n")


if __name__ == "__main__":
    main()

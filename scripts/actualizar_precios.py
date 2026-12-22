#!/usr/bin/env python3
"""Actualiza data/precios.json con el precio piso publicado en internet."""
import json
import os
import re
import time
import urllib.request
from datetime import datetime, timedelta, timezone
from html import unescape

URL = "https://preciochatarramx.com/"
RUTA_JSON = os.path.join(
    os.path.dirname(os.path.abspath(__file__)), "..", "data", "precios.json"
)
USER_AGENT = (
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
)
TIMEOUT_S = 15
PRECIO_MINIMO = 0.5
PRECIO_MAXIMO = 500.0
MAX_CELDAS = 4
ZONA_PACHUCA = timezone(timedelta(hours=-6))
MESES = ("Ene", "Feb", "Mar", "Abr", "May", "Jun",
         "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")

# Se comparan contra el inicio del nombre publicado en la tabla.
PATRONES = {
    "cobre_1ra": r"cobre\s+(de\s+)?(primera|1ra|1a)\b",
    "cobre_quemado": r"cobre\s+(quemado|(de\s+)?(segunda|2da|2a))\b",
    "bronce": r"bronce\b(?!\s+y\b)",
    "aluminio_perfil": r"(aluminio\s+(de\s+)?perfil|perfil\s+(de\s+)?aluminio)\b",
    "latas_aluminio": r"(latas?|botes?)\s+(de\s+)?aluminio\b",
    "fierro_pesado": r"fierro\s+(viejo\s+)?pesado\b",
    "fierro_mixto": r"fierro\s+(viejo\s+)?(revuelto|mixto)\b",
    "lamina": r"l[aá]mina\b",
    "pet": r"(botellas?\s+(de\s+)?)?pet\b(?!\s+y\b)",
    "carton": r"cart[oó]n\b(?!\s+y\b)",
}
NUMERO = r"\$\s*(\d+(?:\.\d+)?)"
PRECIO = re.compile(NUMERO + r"(?:\s*(?:-|–|—|a)\s*" + NUMERO.replace(r"\$", r"\$?") + r")?")


def descargar():
    peticion = urllib.request.Request(URL, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(peticion, timeout=TIMEOUT_S) as respuesta:
        return respuesta.read().decode("utf-8", errors="replace")


def separar_celdas(html):
    """Convierte el HTML en la lista de textos visibles, en orden."""
    html = re.sub(r"(?is)<(script|style)\b.*?</\1\s*>", " ", html)
    html = re.sub(r"(?s)<!--.*?-->", " ", html)
    textos = (" ".join(unescape(t).split()) for t in re.split(r"<[^>]+>", html))
    return [t for t in textos if t]


def es_material(celda):
    return any(re.match(p, celda, re.I) for p in PATRONES.values())


def extraer_precio(celdas, patron):
    """Precio menor junto al nombre, sin cruzar a la fila de otro material."""
    for i, celda in enumerate(celdas):
        if not re.match(patron, celda, re.I):
            continue
        for siguiente in celdas[i + 1:i + 1 + MAX_CELDAS]:
            if es_material(siguiente) or siguiente.lower().startswith("por kilo"):
                break
            encontrado = PRECIO.fullmatch(siguiente)
            if encontrado:
                precio = min(float(n) for n in encontrado.groups() if n)
                if PRECIO_MINIMO < precio < PRECIO_MAXIMO:
                    return precio
                break
    return None


def guardar(datos):
    """Escribe a un temporal y reemplaza, para no dejar nunca un JSON a medias."""
    temporal = RUTA_JSON + ".tmp"
    with open(temporal, "w", encoding="utf-8") as archivo:
        json.dump(datos, archivo, ensure_ascii=False, indent=2)
        archivo.write("\n")
    os.replace(temporal, RUTA_JSON)


def main():
    with open(RUTA_JSON, encoding="utf-8") as archivo:
        datos = json.load(archivo)

    try:
        celdas = separar_celdas(descargar())
    except Exception as error:
        print(f"::warning::No se pudo leer {URL}: {error}. Se conservan los precios.")
        return

    leidos = 0
    for material in datos["materiales"]:
        patron = PATRONES.get(material["id"])
        precio = extraer_precio(celdas, patron) if patron else None
        if precio is None:
            print(f"::warning::{material['nombre']}: no encontrado, "
                  f"se conserva {material['precio_piso']}")
            continue
        print(f"{material['nombre']}: {material['precio_piso']} -> {precio}")
        material["precio_piso"] = precio
        leidos += 1

    if leidos == 0:
        print("::warning::Ningún material leído. Archivo sin cambios.")
        return

    ahora = datetime.now(ZONA_PACHUCA)
    datos["fecha_texto"] = f"{ahora.day:02d} {MESES[ahora.month - 1]} {ahora.year}"
    datos["epoch_ms"] = int(time.time() * 1000)
    guardar(datos)
    print(f"{leidos} de {len(datos['materiales'])} materiales actualizados.")


if __name__ == "__main__":
    main()

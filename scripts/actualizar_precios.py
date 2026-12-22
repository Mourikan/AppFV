#!/usr/bin/env python3
"""Actualiza data/precios.json con un motor híbrido.

Cobre, bronce y aluminio: metal internacional (USD/kg) x dólar (MXN) x pureza,
moderado con el máximo del portal mexicano cuando la bolsa se dispara.
Resto de materiales: precio mínimo publicado en el portal mexicano.
Al final se castiga el precio de los materiales volátiles según data/historial.json.
"""
import json
import os
import re
import statistics
import time
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone
from html import unescape

URL_PORTAL = "https://preciochatarramx.com/"
URL_DOLAR = "https://open.er-api.com/v6/latest/USD"
URL_YAHOO = "https://query1.finance.yahoo.com/v8/finance/chart/"
URL_KITCO = "https://www.kitco.com/price/base-metals/"
CARPETA_DATOS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "data")
RUTA_JSON = os.path.join(CARPETA_DATOS, "precios.json")
RUTA_HISTORIAL = os.path.join(CARPETA_DATOS, "historial.json")
# Yahoo responde 429 a los User-Agent largos de navegador.
USER_AGENT = "Mozilla/5.0"
TIMEOUT_S = 15
PRECIO_MINIMO = 0.5
PRECIO_MAXIMO = 500.0
MAX_CELDAS = 4
ZONA_PACHUCA = timezone(timedelta(hours=-6))
MESES = ("Ene", "Feb", "Mar", "Abr", "May", "Jun",
         "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")

LIBRAS_POR_KG = 2.20462
RANGO_DOLAR = (12.0, 35.0)

# metal: (símbolo Yahoo, factor para pasar a USD/kg, página Kitco, rango en USD/kg)
METALES = {
    "cobre": ("HG=F", LIBRAS_POR_KG, "copper", (4.0, 25.0)),
    "aluminio": ("ALI=F", 1 / 1000.0, "aluminum", (1.0, 10.0)),
}
PUREZAS = {
    "cobre_1ra": ("cobre", 0.88),
    "cobre_quemado": ("cobre", 0.76),
    "bronce": ("cobre", 0.52),
    "aluminio_perfil": ("aluminio", 0.55),
    "aluminio_grueso": ("aluminio", 0.62),
    "latas_aluminio": ("aluminio", 0.42),
}
FACTOR_CABLE = 0.42  # cable_cobre = cobre_1ra x factor

# Doble filtro: si la bolsa supera por más de 25 % al máximo del portal, se mezclan.
CON_DOBLE_FILTRO = (
    "cobre_1ra", "cobre_quemado", "bronce", "aluminio_perfil", "latas_aluminio"
)
EXCESO_MAXIMO = 1.25
PESO_BOLSA = 0.7
PESO_PORTAL = 0.3

# Escudo de volatilidad
DIAS_MEMORIA = 14
DIAS_VENTANA = 7
DIAS_MINIMOS = 3
CV_TOLERADO = 0.01
CASTIGO_MAXIMO = 0.05
FACTOR_CASTIGO = 1.5

# Se comparan contra el inicio del nombre publicado en la tabla.
PATRONES = {
    "cobre_1ra": r"cobre\s+(de\s+)?(primera|1ra|1a)\b",
    "cobre_quemado": r"cobre\s+(quemado|(de\s+)?(segunda|2da|2a))\b",
    "bronce": r"bronce\b(?!\s+y\b)",
    "aluminio_perfil": r"(aluminio\s+(de\s+)?perfil|perfil\s+(de\s+)?aluminio)\b",
    "latas_aluminio": r"(latas?|botes?)\s+(de\s+)?aluminio\b",
    "acero_inoxidable": r"(acero\s+)?inoxidable\b",
    "bateria_carro": r"(bater[ií]as?|acumulador(es)?)\s+(de\s+)?(autos?|carros?)\b",
    "plastico_duro": r"pl[aá]stico\s+duro\b",
    "papel_archivo": r"papel\s+(de\s+)?archivo\b",
    "fierro_pesado": r"fierro\s+(viejo\s+)?pesado\b",
    "fierro_mixto": r"fierro\s+(viejo\s+)?(revuelto|mixto)\b",
    "lamina": r"l[aá]mina\b",
    "pet": r"(botellas?\s+(de\s+)?)?pet\b(?!\s+y\b)",
    "carton": r"cart[oó]n\b(?!\s+y\b)",
}
NUMERO = r"\$\s*(\d+(?:\.\d+)?)"
PRECIO = re.compile(NUMERO + r"(?:\s*(?:-|–|—|a)\s*" + NUMERO.replace(r"\$", r"\$?") + r")?")


def descargar(url):
    peticion = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(peticion, timeout=TIMEOUT_S) as respuesta:
        return respuesta.read().decode("utf-8", errors="replace")


def en_rango(valor, rango):
    minimo, maximo = rango
    if not minimo < valor < maximo:
        raise ValueError(f"{valor} fuera de rango ({minimo} a {maximo})")
    return valor


def leer_dolar():
    return en_rango(float(json.loads(descargar(URL_DOLAR))["rates"]["MXN"]), RANGO_DOLAR)


def leer_yahoo(metal):
    simbolo, factor, _, rango = METALES[metal]
    datos = json.loads(descargar(URL_YAHOO + urllib.parse.quote(simbolo)))
    meta = datos["chart"]["result"][0]["meta"]
    if meta["currency"] != "USD":
        raise ValueError(f"moneda inesperada: {meta['currency']}")
    return en_rango(float(meta["regularMarketPrice"]) * factor, rango)


def leer_kitco(metal):
    """La página trae una tabla por unidad; se usa la fila "Kilo" (USD/kg)."""
    _, _, pagina, rango = METALES[metal]
    celdas = separar_celdas(descargar(URL_KITCO + pagina))
    return en_rango(float(celdas[celdas.index("Kilo") + 1].replace(",", "")), rango)


def leer_metal(metal):
    """Cotización internacional en USD/kg: Yahoo y, si falla, Kitco."""
    usd_kg = intentar(f"Yahoo {metal}", leer_yahoo, metal)
    if usd_kg is None:
        usd_kg = intentar(f"Kitco {metal}", leer_kitco, metal)
    return usd_kg


def intentar(nombre, funcion, *args):
    """Ejecuta una fuente; si falla avisa y devuelve None sin afectar a las demás."""
    try:
        return funcion(*args)
    except Exception as error:
        print(f"::warning::{nombre}: {error!r}")
        return None


def precios_metales():
    dolar = intentar("Dólar", leer_dolar)
    if dolar is None:
        return {}
    print(f"USD/MXN: {dolar:.4f}")
    cotizaciones = {metal: leer_metal(metal) for metal in METALES}
    for metal, usd_kg in cotizaciones.items():
        if usd_kg is not None:
            print(f"{metal.capitalize()}: {usd_kg:.4f} USD/kg")
    return {
        id_: round(cotizaciones[metal] * dolar * pureza, 2)
        for id_, (metal, pureza) in PUREZAS.items()
        if cotizaciones[metal] is not None
    }


def rangos_portal():
    html = intentar("Portal MX", descargar, URL_PORTAL)
    if html is None:
        return {}
    celdas = separar_celdas(html)
    rangos = {id_: extraer_rango(celdas, patron) for id_, patron in PATRONES.items()}
    return {id_: rango for id_, rango in rangos.items() if rango is not None}


def precios_crudos():
    """Precio del día por material, ya con doble filtro y antes del escudo."""
    precios = precios_metales()
    portal = rangos_portal()
    for id_ in CON_DOBLE_FILTRO:
        if id_ in precios and id_ in portal:
            bolsa, maximo = precios[id_], portal[id_][1]
            if bolsa > maximo * EXCESO_MAXIMO:
                precios[id_] = round(PESO_BOLSA * bolsa + PESO_PORTAL * maximo, 2)
                print(f"Doble filtro {id_}: {bolsa} -> {precios[id_]}")
    if "cobre_1ra" in precios:
        precios["cable_cobre"] = round(precios["cobre_1ra"] * FACTOR_CABLE, 2)
    for id_, (minimo, _) in portal.items():
        if id_ not in PUREZAS:
            precios[id_] = minimo
    return precios


def leer_historial():
    try:
        with open(RUTA_HISTORIAL, encoding="utf-8") as archivo:
            historial = json.load(archivo)
        return [r for r in historial if r["fecha"] and isinstance(r["precios"], dict)]
    except FileNotFoundError:
        return []
    except (ValueError, KeyError, TypeError) as error:
        print(f"::warning::Historial ilegible, se reinicia: {error!r}")
        return []


def agregar_al_historial(historial, fecha, precios):
    """Un registro por día; si se repite el día, el dato nuevo reemplaza al anterior."""
    por_dia = {r["fecha"]: r["precios"] for r in historial}
    por_dia[fecha] = {**por_dia.get(fecha, {}), **precios}
    return [{"fecha": f, "precios": por_dia[f]} for f in sorted(por_dia)][-DIAS_MEMORIA:]


def calcular_castigo(historial, id_):
    serie = [r["precios"][id_] for r in historial if id_ in r["precios"]][-DIAS_VENTANA:]
    if len(serie) < DIAS_MINIMOS:
        return 0.0
    cv = statistics.pstdev(serie) / statistics.fmean(serie)
    return min(CASTIGO_MAXIMO, cv * FACTOR_CASTIGO) if cv > CV_TOLERADO else 0.0


def separar_celdas(html):
    """Convierte el HTML en la lista de textos visibles, en orden."""
    html = re.sub(r"(?is)<(script|style)\b.*?</\1\s*>", " ", html)
    html = re.sub(r"(?s)<!--.*?-->", " ", html)
    textos = (" ".join(unescape(t).split()) for t in re.split(r"<[^>]+>", html))
    return [t for t in textos if t]


def es_material(celda):
    return any(re.match(p, celda, re.I) for p in PATRONES.values())


def extraer_rango(celdas, patron):
    """Precio (mínimo, máximo) junto al nombre, sin cruzar a la fila de otro material."""
    for i, celda in enumerate(celdas):
        if not re.match(patron, celda, re.I):
            continue
        for siguiente in celdas[i + 1:i + 1 + MAX_CELDAS]:
            if es_material(siguiente) or siguiente.lower() == "por kilo":
                break
            encontrado = PRECIO.fullmatch(siguiente)
            if encontrado:
                precios = [float(n) for n in encontrado.groups() if n]
                if all(PRECIO_MINIMO < p < PRECIO_MAXIMO for p in precios):
                    return min(precios), max(precios)
                break
    return None


def guardar(ruta, datos):
    """Escribe a un temporal y reemplaza, para no dejar nunca un JSON a medias."""
    temporal = ruta + ".tmp"
    with open(temporal, "w", encoding="utf-8") as archivo:
        json.dump(datos, archivo, ensure_ascii=False, indent=2)
        archivo.write("\n")
    os.replace(temporal, ruta)


def main():
    with open(RUTA_JSON, encoding="utf-8") as archivo:
        datos = json.load(archivo)

    ahora = datetime.now(ZONA_PACHUCA)
    nuevos = precios_crudos()
    historial = agregar_al_historial(leer_historial(), ahora.date().isoformat(), nuevos)
    leidos = 0
    for material in datos["materiales"]:
        crudo = nuevos.get(material["id"])
        if crudo is None:
            print(f"::warning::{material['nombre']}: sin dato, "
                  f"se conserva {material['precio_piso']}")
            continue
        castigo = calcular_castigo(historial, material["id"])
        precio = round(crudo * (1.0 - castigo), 2)
        nota = f" (escudo -{castigo:.1%})" if castigo else ""
        print(f"{material['nombre']}: {material['precio_piso']} -> {precio}{nota}")
        material["precio_piso"] = precio
        leidos += 1

    if leidos == 0:
        print("::warning::Ningún material leído. Archivos sin cambios.")
        return

    # La fecha depende solo del cobre: si falla, la alerta de 3 días debe activarse.
    if "cobre_1ra" in nuevos:
        datos["fecha_texto"] = f"{ahora.day:02d} {MESES[ahora.month - 1]} {ahora.year}"
        datos["epoch_ms"] = int(time.time() * 1000)
    else:
        print(f"::warning::Sin cobre: se conserva la fecha {datos['fecha_texto']}")
    guardar(RUTA_JSON, datos)
    guardar(RUTA_HISTORIAL, historial)
    print(f"{leidos} de {len(datos['materiales'])} materiales actualizados.")


if __name__ == "__main__":
    main()

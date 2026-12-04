"""Cruza las coordenadas de la CNE con áreas geoestadísticas municipales del INEGI.

Requiere Python 3 y Shapely 2. Ejecutar desde la raíz con:
    python tools/generar_municipios.py
"""

import argparse
import csv
import json
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.error import URLError
from urllib.request import Request, urlopen
from xml.etree import ElementTree

from shapely import Point, STRtree, make_valid
from shapely.geometry import shape


CNE = "https://publicacionexterna.azurewebsites.net/publicaciones/places"
INEGI = "https://gaia.inegi.org.mx/wscatgeo/v2"
SALIDA = Path("app/src/main/assets/municipios_cne.tsv")


def descargar(url):
    solicitud = Request(url, headers={"User-Agent": "GazoSmart/1.0"})
    for intento in range(3):
        try:
            with urlopen(solicitud, timeout=45) as respuesta:
                return respuesta.read()
        except (URLError, TimeoutError):
            if intento == 2:
                raise
            time.sleep(intento + 1)


def cargar_municipios(entidad):
    codigo = entidad["cve_ent"]
    datos = json.loads(descargar(f"{INEGI}/geo/mgem/{codigo}"))
    fuente = datos["metadatos"]["Fuente_informacion_vectorial"]
    municipios = []
    for registro in datos["features"]:
        propiedades = registro["properties"]
        poligono = shape(registro["geometry"])
        if not poligono.is_valid:
            poligono = make_valid(poligono)
        municipios.append(
            (propiedades["cvegeo"], propiedades["nomgeo"], entidad["nomgeo"], poligono)
        )
    if len(municipios) != datos["totalReg"] or not municipios:
        raise ValueError(f"Descarga incompleta para {entidad['nomgeo']}")
    print(f"{entidad['nomgeo']}: {len(municipios)} áreas", flush=True)
    return fuente, municipios


def cargar_estaciones():
    raiz = ElementTree.fromstring(descargar(CNE))
    if raiz.tag != "places":
        raise ValueError("El catálogo de estaciones de la CNE cambió de formato")
    estaciones = {}
    for elemento in raiz.findall("place"):
        permiso = elemento.findtext("cre_id", "").strip().upper()
        try:
            longitud = float(elemento.findtext("location/x", ""))
            latitud = float(elemento.findtext("location/y", ""))
        except ValueError:
            continue
        if permiso and -180 <= longitud <= 180 and -90 <= latitud <= 90:
            estaciones.setdefault(permiso, set()).add((longitud, latitud))
    if not estaciones:
        raise ValueError("La CNE no devolvió estaciones con coordenadas")
    return estaciones


def generar(salida):
    entidades = json.loads(descargar(f"{INEGI}/mgee/"))["datos"]
    if len({entidad["cve_ent"] for entidad in entidades}) != 32:
        raise ValueError("El catálogo del INEGI no contiene las 32 entidades")

    estaciones = cargar_estaciones()
    with ThreadPoolExecutor(max_workers=6) as ejecutor:
        descargas = list(ejecutor.map(cargar_municipios, entidades))
    fuentes = {fuente for fuente, _ in descargas}
    if len(fuentes) != 1:
        raise ValueError("El INEGI devolvió cartografía de diferentes ediciones")
    municipios = []
    for _, registros in descargas:
        municipios.extend(registros)
    indice = STRtree([poligono for _, _, _, poligono in municipios])

    filas = []
    for permiso, coordenadas in sorted(estaciones.items()):
        if len(coordenadas) != 1:
            continue
        punto = Point(*next(iter(coordenadas)))
        coincidencias = indice.query(punto, predicate="within")
        if len(coincidencias) == 1:
            clave, municipio, estado, _ = municipios[coincidencias[0]]
            filas.append((permiso, clave, municipio, estado))
    if not filas:
        raise ValueError("Ninguna estación coincide con la cartografía")

    salida.parent.mkdir(parents=True, exist_ok=True)
    temporal = salida.with_suffix(".tmp")
    with temporal.open("w", encoding="utf-8", newline="") as archivo:
        archivo.write(f"# Fuente de cartografía: {next(iter(fuentes))}\n")
        archivo.write("# Fuente de coordenadas y permisos: Comisión Nacional de Energía.\n")
        archivo.write("# Cruce geográfico realizado por GazoSmart.\n")
        escritor = csv.writer(archivo, delimiter="\t", lineterminator="\n")
        escritor.writerow(("permiso", "clave", "municipio", "entidad"))
        escritor.writerows(filas)
    temporal.replace(salida)
    print(f"{len(filas)} de {len(estaciones)} permisos con municipio estimado.")


if __name__ == "__main__":
    argumentos = argparse.ArgumentParser(description=__doc__)
    argumentos.add_argument("--salida", type=Path, default=SALIDA)
    generar(argumentos.parse_args().salida)

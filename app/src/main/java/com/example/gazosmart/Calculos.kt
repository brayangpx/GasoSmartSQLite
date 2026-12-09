package com.example.gazosmart

import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val RADIO_TIERRA_KM = 6371.0

fun precioCombustible(g: Gasolinera, combustible: String): Double? {
    if (g.preciosPorConfirmar.isNotEmpty() && combustible in g.preciosPorConfirmar.split(", ")) {
        return null
    }
    return when (combustible) {
        "Regular" -> g.precioRegular
        "Premium" -> g.precioPremium
        "Diésel" -> g.precioDiesel
        else -> null
    }
}

fun distanciaKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val rLat1 = Math.toRadians(lat1)
    val rLat2 = Math.toRadians(lat2)

    val a = sin(dLat / 2).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt(1.0 - a))
    return RADIO_TIERRA_KM * c
}

fun distanciaEstacionKm(
    gasolinera: Gasolinera,
    latUsuario: Double?,
    lonUsuario: Double?
): Double? {
    val latEstacion = gasolinera.latitud
    val lonEstacion = gasolinera.longitud
    if (latUsuario != null && lonUsuario != null && latEstacion != null && lonEstacion != null) {
        return distanciaKm(latUsuario, lonUsuario, latEstacion, lonEstacion)
    }
    return null
}

data class EstimacionTraslado(
    val distanciaKm: Double,
    val litrosEstimados: Double,
    val costoEstimadoMxn: Double?
)

fun estimarTraslado(
    distanciaIdaKm: Double?,
    rendimientoKmPorLitro: Double?,
    precioPorLitro: Double?
): EstimacionTraslado? {
    if (distanciaIdaKm == null || !distanciaIdaKm.isFinite() || distanciaIdaKm < 0.0) return null
    if (rendimientoKmPorLitro == null || !rendimientoKmPorLitro.isFinite() || rendimientoKmPorLitro <= 0.0) {
        return null
    }
    val litros = distanciaIdaKm / rendimientoKmPorLitro
    val costo = if (precioPorLitro != null && precioPorLitro.isFinite() && precioPorLitro > 0.0) {
        litros * precioPorLitro
    } else {
        null
    }
    return EstimacionTraslado(
        distanciaKm = distanciaIdaKm,
        litrosEstimados = litros,
        costoEstimadoMxn = costo
    )
}

data class RecomendacionUbicacion(
    val gasolinera: Gasolinera,
    val distanciaKm: Double,
    val precioLitro: Double,
    val dentroDeZonaCercana: Boolean,
    val explicacion: String
)

fun seleccionarEstacionPorPrioridad(
    lista: List<Gasolinera>,
    latUsuario: Double,
    lonUsuario: Double,
    combustible: String,
    prioridad: String,
    radioBusquedaKm: Double = 10.0
): RecomendacionUbicacion? {
    data class Candidata(val gasolinera: Gasolinera, val distancia: Double, val precio: Double)

    val candidatas = lista.mapNotNull { gasolinera ->
        if (!gasolinera.activa) return@mapNotNull null
        val precio = precioCombustible(gasolinera, combustible) ?: return@mapNotNull null
        val dist = distanciaEstacionKm(gasolinera, latUsuario, lonUsuario) ?: return@mapNotNull null
        Candidata(gasolinera, dist, precio)
    }
    if (candidatas.isEmpty()) return null

    val enZona = candidatas.filter { it.distancia <= radioBusquedaKm }
    val enZonaAmpliada = if (enZona.isNotEmpty()) enZona else candidatas.filter { it.distancia <= radioBusquedaKm * 2.5 }
    val grupoEvaluado = when {
        enZona.isNotEmpty() -> enZona
        enZonaAmpliada.isNotEmpty() -> enZonaAmpliada
        else -> candidatas
    }
    val estaEnZonaOriginal = enZona.isNotEmpty()

    return when (prioridad) {
        "Menor distancia" -> {
            val elegida = candidatas.minWithOrNull(compareBy<Candidata> { it.distancia }.thenBy { it.precio })
                ?: return null
            val enRadio = elegida.distancia <= radioBusquedaKm
            RecomendacionUbicacion(
                gasolinera = elegida.gasolinera,
                distanciaKm = elegida.distancia,
                precioLitro = elegida.precio,
                dentroDeZonaCercana = enRadio,
                explicacion = "Más cercana (${String.format("%.1f", elegida.distancia)} km) · " +
                    "$combustible a ${String.format("%.2f", elegida.precio)} MXN/L"
            )
        }
        else -> {
            val elegida = grupoEvaluado.minWithOrNull(compareBy<Candidata> { it.precio }.thenBy { it.distancia })
                ?: return null
            val avisoZona = if (estaEnZonaOriginal) {
                "en un radio de ${String.format("%.0f", radioBusquedaKm)} km"
            } else {
                "más cercana disponible (${String.format("%.1f", elegida.distancia)} km)"
            }
            RecomendacionUbicacion(
                gasolinera = elegida.gasolinera,
                distanciaKm = elegida.distancia,
                precioLitro = elegida.precio,
                dentroDeZonaCercana = estaEnZonaOriginal,
                explicacion = "Menor precio $avisoZona: ${String.format("%.2f", elegida.precio)} MXN/L · " +
                    "a ${String.format("%.1f", elegida.distancia)} km"
            )
        }
    }
}

data class EstadisticasPrecios(
    val minimo: Double,
    val maximo: Double,
    val promedio: Double,
    val masBaratas: List<Gasolinera>,
    val masCaras: List<Gasolinera>
)

fun estadisticasPrecios(lista: List<Gasolinera>, combustible: String): EstadisticasPrecios? {
    val validas = lista.filter { it.activa }.mapNotNull { gasolinera ->
        precioCombustible(gasolinera, combustible)?.let { gasolinera to it }
    }
    if (validas.isEmpty()) return null
    val minimo = validas.minOf { it.second }
    val maximo = validas.maxOf { it.second }
    return EstadisticasPrecios(
        minimo, maximo, validas.map { it.second }.average(),
        validas.filter { it.second == minimo }.map { it.first },
        validas.filter { it.second == maximo }.map { it.first }
    )
}

fun promedioEvaluacion(e: EvaluacionServicio): Double = (e.atencion + e.limpieza + e.rapidez) / 3.0

fun mejorEvaluadas(
    gasolineras: List<Gasolinera>,
    evaluaciones: List<EvaluacionServicio>
): List<Gasolinera> {
    val porGasolinera = evaluaciones.groupBy { it.gasolineraID }
    val notas = gasolineras.filter { it.activa }.mapNotNull { gasolinera ->
        porGasolinera[gasolinera.id]?.let { notas ->
            gasolinera to notas.map(::promedioEvaluacion).average()
        }
    }
    val maxima = notas.maxOfOrNull { it.second } ?: return emptyList()
    return notas.filter { it.second == maxima }.map { it.first }
}

fun costoCarga(litros: Double, precio: Double): Double = litros * precio

fun costoExtraDesvio(desvioIdaKm: Double, rendimiento: Double, precio: Double): Double =
    desvioIdaKm * 2 / rendimiento * precio

data class ResultadoCosto(
    val gasolinera: Gasolinera,
    val carga: Double,
    val extra: Double,
    val total: Double,
    val distanciaIdaUsadaKm: Double = gasolinera.distanciaDesvioIdaKm ?: 0.0
)

fun compararCostos(
    lista: List<Gasolinera>,
    combustible: String,
    litros: Double,
    rendimiento: Double,
    latUsuario: Double? = null,
    lonUsuario: Double? = null
): List<ResultadoCosto> {
    if (!litros.isFinite() || litros <= 0 || !rendimiento.isFinite() || rendimiento <= 0) {
        return emptyList()
    }

    val resultados = mutableListOf<ResultadoCosto>()
    for (gasolinera in lista) {
        if (!gasolinera.activa) continue
        val precio = precioCombustible(gasolinera, combustible) ?: continue
        val desvio = gasolinera.distanciaDesvioIdaKm
            ?: distanciaEstacionKm(gasolinera, latUsuario, lonUsuario)
            ?: continue
        val carga = costoCarga(litros, precio)
        val extra = costoExtraDesvio(desvio, rendimiento, precio)
        resultados.add(ResultadoCosto(gasolinera, carga, extra, carga + extra, desvio))
    }
    return resultados.sortedBy { it.total }
}

fun ultimosReportes(reportes: List<ReporteSaturacion>): Map<Int, ReporteSaturacion> {
    val ultimos = mutableMapOf<Int, ReporteSaturacion>()
    for (reporte in reportes) {
        val anterior = ultimos[reporte.gasolineraID]
        if (anterior == null || reporte.fechaHora >= anterior.fechaHora) {
            ultimos[reporte.gasolineraID] = reporte
        }
    }
    return ultimos
}

data class Recomendacion(val gasolineras: List<Gasolinera>, val explicacion: String)

fun obtenerRecomendacion(
    lista: List<Gasolinera>,
    evaluaciones: List<EvaluacionServicio>,
    reportes: List<ReporteSaturacion>,
    criterio: String,
    combustible: String,
    litros: Double,
    rendimiento: Double,
    latUsuario: Double? = null,
    lonUsuario: Double? = null,
    radioBusquedaKm: Double = 10.0
): Recomendacion? {
    val candidatas = lista.filter { it.activa && precioCombustible(it, combustible) != null }
    if (candidatas.isEmpty()) return null

    if ((criterio == "Menor precio" || criterio == "Menor distancia") &&
        latUsuario != null && lonUsuario != null
    ) {
        val porUbicacion = seleccionarEstacionPorPrioridad(
            lista = candidatas,
            latUsuario = latUsuario,
            lonUsuario = lonUsuario,
            combustible = combustible,
            prioridad = criterio,
            radioBusquedaKm = radioBusquedaKm
        )
        if (porUbicacion != null) {
            return Recomendacion(listOf(porUbicacion.gasolinera), porUbicacion.explicacion)
        }
    }

    return when (criterio) {
        "Menor distancia" -> {
            val conDesvio = candidatas.mapNotNull { g ->
                g.distanciaDesvioIdaKm?.let { g to it }
            }
            val minimo = conDesvio.minOfOrNull { it.second } ?: return null
            Recomendacion(
                conDesvio.filter { it.second == minimo }.map { it.first },
                "Menor distancia registrada: ${"%.1f".format(minimo)} km"
            )
        }
        "Menor precio" -> {
            val minimo = candidatas.mapNotNull { precioCombustible(it, combustible) }.minOrNull()
                ?: return null
            Recomendacion(
                candidatas.filter { precioCombustible(it, combustible) == minimo },
                "Menor precio de $combustible: ${"%.2f".format(minimo)} MXN/L"
            )
        }
        "Menor costo total" -> {
            val costos = compararCostos(candidatas, combustible, litros, rendimiento, latUsuario, lonUsuario)
            val minimo = costos.firstOrNull()?.total ?: return null
            Recomendacion(
                costos.filter { it.total == minimo }.map { it.gasolinera },
                "Menor costo de carga más traslado: ${"%.2f".format(minimo)} MXN"
            )
        }
        "Mejor atención" -> {
            val porGasolinera = evaluaciones.groupBy { it.gasolineraID }
            val notas = candidatas.mapNotNull { gasolinera ->
                porGasolinera[gasolinera.id]?.let { notas ->
                    gasolinera to notas.map { it.atencion }.average()
                }
            }
            val maximo = notas.maxOfOrNull { it.second } ?: return null
            Recomendacion(
                notas.filter { it.second == maximo }.map { it.first },
                "Mayor promedio de atención: ${"%.2f".format(maximo)} de 5"
            )
        }
        "Menor espera" -> {
            val reportesRecientes = ultimosReportes(reportes)
                .filterValues { esReporteReciente(it.fechaHora) }
            val esperas = candidatas.mapNotNull { gasolinera ->
                reportesRecientes[gasolinera.id]?.let { gasolinera to it.esperaMinutos }
            }
            val minimo = esperas.minOfOrNull { it.second } ?: return null
            Recomendacion(
                esperas.filter { it.second == minimo }.map { it.first },
                "Menor espera reportada recientemente: $minimo minutos. Es un reporte local."
            )
        }
        else -> null
    }
}

fun semaforoPrecio(precio: Double, promedio: Double): String = when {
    precio < promedio -> "Por debajo del promedio"
    precio > promedio -> "Por encima del promedio"
    else -> "Igual al promedio"
}

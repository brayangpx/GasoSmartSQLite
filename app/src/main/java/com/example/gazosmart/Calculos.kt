package com.example.gazosmart

import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion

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
    val total: Double
)

fun compararCostos(
    lista: List<Gasolinera>,
    combustible: String,
    litros: Double,
    rendimiento: Double
): List<ResultadoCosto> {
    if (!litros.isFinite() || litros <= 0 || !rendimiento.isFinite() || rendimiento <= 0) {
        return emptyList()
    }

    val resultados = mutableListOf<ResultadoCosto>()
    for (gasolinera in lista) {
        if (!gasolinera.activa) continue
        val precio = precioCombustible(gasolinera, combustible) ?: continue
        val desvio = gasolinera.distanciaDesvioIdaKm ?: continue
        val carga = costoCarga(litros, precio)
        val extra = costoExtraDesvio(desvio, rendimiento, precio)
        resultados.add(ResultadoCosto(gasolinera, carga, extra, carga + extra))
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
    rendimiento: Double
): Recomendacion? {
    val candidatas = lista.filter { it.activa && precioCombustible(it, combustible) != null }
    if (candidatas.isEmpty()) return null

    return when (criterio) {
        "Menor precio" -> {
            val minimo = candidatas.mapNotNull { precioCombustible(it, combustible) }.minOrNull()
                ?: return null
            Recomendacion(
                candidatas.filter { precioCombustible(it, combustible) == minimo },
                "Menor precio de $combustible: ${"%.2f".format(minimo)} MXN/L"
            )
        }
        "Menor costo total" -> {
            val costos = compararCostos(candidatas, combustible, litros, rendimiento)
            val minimo = costos.firstOrNull()?.total ?: return null
            Recomendacion(
                costos.filter { it.total == minimo }.map { it.gasolinera },
                "Menor costo de carga más desvío: ${"%.2f".format(minimo)} MXN"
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

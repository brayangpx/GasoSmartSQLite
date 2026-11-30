package com.example.gazosmart

import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion

fun precioCombustible(g: Gasolinera, combustible: String): Double? = when (combustible) {
    "Regular" -> g.precioRegular
    "Premium" -> g.precioPremium
    "Diésel" -> g.precioDiesel
    else -> null
}

data class EstadisticasPrecios(
    val minimo: Double,
    val maximo: Double,
    val promedio: Double,
    val masBaratas: List<Gasolinera>,
    val masCaras: List<Gasolinera>
)

fun estadisticasPrecios(lista: Array<Gasolinera?>, total: Int, combustible: String): EstadisticasPrecios? {
    val validas = mutableListOf<Pair<Gasolinera, Double>>()
    for (i in 0 until total) {
        val g = lista[i]
        if (g != null && g.activa) {
            val p = precioCombustible(g, combustible)
            if (p != null) validas.add(Pair(g, p))
        }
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

fun promedioServicio(id: Int, lista: Array<EvaluacionServicio?>, total: Int): Double? {
    var suma = 0.0
    var cantidad = 0
    for (i in 0 until total) {
        val e = lista[i]
        if (e != null && e.gasolineraID == id) {
            suma += promedioEvaluacion(e)
            cantidad++
        }
    }
    return if (cantidad == 0) null else suma / cantidad
}

fun promedioAtencion(id: Int, lista: Array<EvaluacionServicio?>, total: Int): Double? {
    var suma = 0.0
    var cantidad = 0
    for (i in 0 until total) {
        val e = lista[i]
        if (e != null && e.gasolineraID == id) {
            suma += e.atencion
            cantidad++
        }
    }
    return if (cantidad == 0) null else suma / cantidad
}

fun mejorEvaluadas(
    gasolineras: Array<Gasolinera?>,
    totalGasolineras: Int,
    evaluaciones: Array<EvaluacionServicio?>,
    totalEvaluaciones: Int
): List<Gasolinera> {
    val notas = mutableListOf<Pair<Gasolinera, Double>>()
    for (i in 0 until totalGasolineras) {
        val g = gasolineras[i]
        if (g != null && g.activa) {
            val promedio = promedioServicio(g.id, evaluaciones, totalEvaluaciones)
            if (promedio != null) notas.add(Pair(g, promedio))
        }
    }
    if (notas.isEmpty()) return emptyList()
    val maxima = notas.maxOf { it.second }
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
    lista: Array<Gasolinera?>,
    total: Int,
    combustible: String,
    litros: Double,
    rendimiento: Double
): List<ResultadoCosto> {
    if (litros <= 0 || rendimiento <= 0) return emptyList()
    val resultados = mutableListOf<ResultadoCosto>()
    for (i in 0 until total) {
        val g = lista[i]
        if (g != null && g.activa) {
            val precio = precioCombustible(g, combustible)
            if (precio != null) {
                val carga = costoCarga(litros, precio)
                val extra = costoExtraDesvio(g.distanciaDesvioIdaKm, rendimiento, precio)
                resultados.add(ResultadoCosto(g, carga, extra, carga + extra))
            }
        }
    }
    return resultados.sortedBy { it.total }
}

fun ultimoReporteGasolinera(id: Int, lista: Array<ReporteSaturacion?>, total: Int): ReporteSaturacion? {
    var ultimo: ReporteSaturacion? = null
    for (i in 0 until total) {
        val r = lista[i]
        if (r != null && r.gasolineraID == id &&
            (ultimo == null || r.fechaHora >= ultimo.fechaHora)) ultimo = r
    }
    return ultimo
}

data class Recomendacion(val gasolineras: List<Gasolinera>, val explicacion: String)

fun obtenerRecomendacion(
    lista: Array<Gasolinera?>,
    total: Int,
    evaluaciones: Array<EvaluacionServicio?>,
    totalEvaluaciones: Int,
    reportes: Array<ReporteSaturacion?>,
    totalReportes: Int,
    criterio: String,
    combustible: String,
    litros: Double,
    rendimiento: Double
): Recomendacion? {
    val candidatas = mutableListOf<Gasolinera>()
    for (i in 0 until total) {
        val g = lista[i]
        if (g != null && g.activa && precioCombustible(g, combustible) != null) candidatas.add(g)
    }
    if (candidatas.isEmpty()) return null
    when (criterio) {
        "Menor precio" -> {
            val minimo = candidatas.mapNotNull { precioCombustible(it, combustible) }.minOrNull() ?: return null
            return Recomendacion(candidatas.filter { precioCombustible(it, combustible) == minimo },
                "Menor precio de $combustible: ${"%.2f".format(minimo)} MXN/L")
        }
        "Menor costo total" -> {
            val costos = compararCostos(lista, total, combustible, litros, rendimiento)
            if (costos.isEmpty()) return null
            val minimo = costos.first().total
            return Recomendacion(costos.filter { it.total == minimo }.map { it.gasolinera },
                "Menor costo de carga más desvío: ${"%.2f".format(minimo)} MXN")
        }
        "Mejor atención" -> {
            val notas = mutableListOf<Pair<Gasolinera, Double>>()
            for (g in candidatas) {
                val promedio = promedioAtencion(g.id, evaluaciones, totalEvaluaciones)
                if (promedio != null) notas.add(Pair(g, promedio))
            }
            if (notas.isEmpty()) return null
            val maximo = notas.maxOf { it.second }
            return Recomendacion(notas.filter { it.second == maximo }.map { it.first },
                "Mayor promedio de atención: ${"%.2f".format(maximo)} de 5")
        }
        "Menor espera" -> {
            val esperas = mutableListOf<Pair<Gasolinera, Int>>()
            for (g in candidatas) {
                val r = ultimoReporteGasolinera(g.id, reportes, totalReportes)
                if (r != null && esReporteReciente(r.fechaHora)) esperas.add(Pair(g, r.esperaMinutos))
            }
            if (esperas.isEmpty()) return null
            val minimo = esperas.minOf { it.second }
            return Recomendacion(esperas.filter { it.second == minimo }.map { it.first },
                "Menor espera reportada recientemente: $minimo minutos; no es un dato en vivo")
        }
    }
    return null
}

fun semaforoPrecio(precio: Double, promedio: Double): String {
    return when {
        precio < promedio -> "Por debajo del promedio"
        precio > promedio -> "Por encima del promedio"
        else -> "Igual al promedio"
    }
}
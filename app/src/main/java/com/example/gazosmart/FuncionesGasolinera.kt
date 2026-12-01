package com.example.gazosmart

import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

fun validarGasolinera(gasolinera: Gasolinera): Boolean {
    val distancia = gasolinera.distanciaDesvioIdaKm
    if (distancia != null && (!distancia.isFinite() || distancia < 0)) return false
    if (gasolinera.permiso != null) return true

    val precios = listOfNotNull(
        gasolinera.precioRegular, gasolinera.precioPremium, gasolinera.precioDiesel
    )
    return gasolinera.nombre.isNotBlank() && gasolinera.direccion.isNotBlank() &&
        gasolinera.municipio.isNotBlank() && precios.isNotEmpty() &&
        precios.all { it.isFinite() && it > 0 }
}

fun coincideBusqueda(gasolinera: Gasolinera, busqueda: String): Boolean =
    gasolinera.nombre.contains(busqueda, ignoreCase = true) ||
        gasolinera.municipio.contains(busqueda, ignoreCase = true) ||
        gasolinera.permiso?.contains(busqueda, ignoreCase = true) == true

fun coincideFiltros(
    gasolinera: Gasolinera,
    busqueda: String,
    combustible: String,
    estado: String,
    saturacion: String,
    reporte: ReporteSaturacion?
): Boolean {
    if (!coincideBusqueda(gasolinera, busqueda)) return false
    if (combustible != "Todos" && precioCombustible(gasolinera, combustible) == null) return false
    if (estado == "Activas" && !gasolinera.activa) return false
    if (estado == "Inactivas" && gasolinera.activa) return false
    return saturacion == "Todas" || (reporte != null && esReporteReciente(reporte.fechaHora) &&
        clasificarSaturacion(reporte.vehiculosEnEspera) == saturacion)
}

fun validarEvaluacion(evaluacion: EvaluacionServicio): Boolean {
    if (evaluacion.atencion !in 1..5 || evaluacion.limpieza !in 1..5 ||
        evaluacion.rapidez !in 1..5
    ) return false

    val formato = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    formato.isLenient = false
    return try {
        val fecha = formato.parse(evaluacion.fecha)
        fecha != null && formato.format(fecha) == evaluacion.fecha
    } catch (_: ParseException) {
        false
    }
}

fun validarReporte(reporte: ReporteSaturacion): Boolean =
    reporte.vehiculosEnEspera >= 0 && reporte.esperaMinutos >= 0

fun clasificarSaturacion(vehiculos: Int): String = when {
    vehiculos <= 2 -> "Baja"
    vehiculos <= 5 -> "Media"
    else -> "Alta"
}

fun esReporteReciente(fechaHora: String): Boolean {
    val formato = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    val fecha = try {
        formato.parse(fechaHora)
    } catch (_: ParseException) {
        null
    }
    return fecha != null && System.currentTimeMillis() - fecha.time in 0..3_600_000L
}

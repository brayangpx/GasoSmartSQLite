package com.example.gazosmart

import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.model.Vehiculo
import java.text.Normalizer
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

val tiposVehiculoDisponibles = listOf("Automóvil", "Camioneta / SUV", "Motocicleta", "Pick-up / Carga")
val prioridadesBusquedaDisponibles = listOf("Menor precio", "Menor distancia")
internal val combustiblesDisponibles = listOf("Regular", "Premium", "Diésel")

fun validarCoordenadas(latitud: Double?, longitud: Double?): Boolean {
    if (latitud == null && longitud == null) return true
    if (latitud == null || longitud == null) return false
    return latitud.isFinite() && longitud.isFinite() &&
        latitud in -90.0..90.0 && longitud in -180.0..180.0
}

fun validarGasolinera(gasolinera: Gasolinera): Boolean {
    val distancia = gasolinera.distanciaDesvioIdaKm
    if (distancia != null && (!distancia.isFinite() || distancia < 0)) return false
    if (!validarCoordenadas(gasolinera.latitud, gasolinera.longitud)) return false
    if (gasolinera.permiso != null) return true

    val precios = listOfNotNull(
        gasolinera.precioRegular, gasolinera.precioPremium, gasolinera.precioDiesel
    )
    return gasolinera.nombre.isNotBlank() && gasolinera.direccion.isNotBlank() &&
        gasolinera.municipio.isNotBlank() && precios.isNotEmpty() &&
        precios.all { it.isFinite() && it > 0 }
}

fun validarVehiculo(vehiculo: Vehiculo): Boolean {
    return vehiculo.nombre.isNotBlank() &&
        vehiculo.tipo.isNotBlank() &&
        vehiculo.rendimientoKmPorLitro.isFinite() &&
        vehiculo.rendimientoKmPorLitro > 0.0 &&
        vehiculo.rendimientoKmPorLitro <= 150.0 &&
        (vehiculo.combustible == null || vehiculo.combustible in combustiblesDisponibles) &&
        (vehiculo.litrosHabituales == null || validarLitrosHabituales(vehiculo.litrosHabituales))
}

fun validarLitrosHabituales(litros: Double): Boolean = litros.isFinite() && litros > 0.0

fun validarPreferencias(preferencias: PreferenciasUsuario): Boolean {
    return preferencias.combustibleHabitual in combustiblesDisponibles &&
        preferencias.prioridadBusqueda in prioridadesBusquedaDisponibles &&
        preferencias.radioBusquedaKm.isFinite() &&
        preferencias.radioBusquedaKm in 1.0..200.0
}

private val tildes = Regex("\\p{M}+")

internal fun normalizarBusqueda(texto: String): String {
    if (texto.all { it.code < 128 }) return texto
    return Normalizer.normalize(texto, Normalizer.Form.NFD).replace(tildes, "")
}

fun coincideBusqueda(gasolinera: Gasolinera, busqueda: String): Boolean {
    if (busqueda.isBlank()) return true
    val texto = normalizarBusqueda(busqueda.trim())
    return normalizarBusqueda(gasolinera.nombre).contains(texto, ignoreCase = true) ||
        normalizarBusqueda(gasolinera.municipio).contains(texto, ignoreCase = true)
}

fun coincideFiltros(
    gasolinera: Gasolinera,
    busqueda: String,
    combustible: String,
    estado: String,
    saturacion: String,
    reporte: ReporteSaturacion?,
    origen: String = "Todos"
): Boolean {
    if (!coincideBusqueda(gasolinera, busqueda)) return false
    if (combustible != "Todos" && precioCombustible(gasolinera, combustible) == null) return false
    if (estado == "Activas" && !gasolinera.activa) return false
    if (estado == "Inactivas" && gasolinera.activa) return false
    if (origen == "Verificadas (API)" && gasolinera.permiso == null) return false
    if (origen == "No verificadas (Manuales)" && gasolinera.permiso != null) return false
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

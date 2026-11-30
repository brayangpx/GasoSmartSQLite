package com.example.gazosmart

import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

fun validarGasolinera(gasolinera: Gasolinera): Boolean {
    if (gasolinera.nombre.isBlank() ||
        gasolinera.direccion.isBlank() ||
        gasolinera.municipio.isBlank()) {
        return false
    }

    val regular = gasolinera.precioRegular
    val premium = gasolinera.precioPremium
    val diesel = gasolinera.precioDiesel

    if (regular != null) {
        if (regular <= 0) {
            return false
        }
    }

    if (premium != null) {
        if (premium <= 0) {
            return false
        }
    }

    if (diesel != null) {
        if (diesel <= 0) {
            return false
        }
    }

    if (regular == null &&
        premium == null &&
        diesel == null) {
        return false
    }

    if (gasolinera.distanciaDesvioIdaKm < 0) {
        return false
    }

    return true
}


fun registrarGasolinera(
    lista: Array<Gasolinera?>,
    total: Int,
    nueva: Gasolinera
): Boolean {
    if (total >= lista.size) {
        return false
    }

    if (!validarGasolinera(nueva)) {
        return false
    }

    for (i in 0 until total) {
        if (lista[i]?.id == nueva.id) {
            return false
        }
    }

    lista[total] = nueva

    return true
}

fun modificarGasolinera(
    lista: Array<Gasolinera?>,
    total: Int,
    modificada: Gasolinera
): Boolean {
    if (!validarGasolinera(modificada)) {
        return false
    }
    for (i in 0 until total) {

        val gasolinera = lista[i]

        if (gasolinera != null && gasolinera.id == modificada.id) {

            gasolinera.nombre = modificada.nombre
            gasolinera.marca = modificada.marca
            gasolinera.direccion = modificada.direccion
            gasolinera.municipio = modificada.municipio
            gasolinera.precioRegular = modificada.precioRegular
            gasolinera.precioPremium = modificada.precioPremium
            gasolinera.precioDiesel = modificada.precioDiesel
            gasolinera.distanciaDesvioIdaKm =
                modificada.distanciaDesvioIdaKm
            gasolinera.activa = modificada.activa

            return true
        }
    }
    return false
}


fun eliminarGasolinera(
    lista: Array<Gasolinera?>,
    total: Int,
    id: Int
): Boolean {

    for (i in 0 until total) {

        if (lista[i]?.id ==id) {

            for (j in i until (total - 1)) {
                lista[j] =lista[j+1]
            }

            lista[total-1] = null

            return true
        }
    }

    return false
}




fun coincideFiltros(
    gasolinera: Gasolinera,
    busqueda: String,
    combustible: String,
    estado: String,
    saturacion: String,
    listaReportes: Array<ReporteSaturacion?>,
    totalReportes: Int
): Boolean {

    val coincideBusqueda =
        gasolinera.nombre.contains(busqueda, ignoreCase = true) ||
                gasolinera.municipio.contains(busqueda, ignoreCase = true)

    val coincideCombustible = when (combustible) {
        "Regular" -> gasolinera.precioRegular != null
        "Premium" -> gasolinera.precioPremium != null
        "Diésel" -> gasolinera.precioDiesel != null
        else -> true
    }

    val coincideEstado = when (estado) {
        "Activas" -> gasolinera.activa
        "Inactivas" -> !gasolinera.activa
        else -> true
    }

    var ultimoReporte: ReporteSaturacion? = null

    for (i in 0 until totalReportes) {
        val reporte = listaReportes[i]

        if (reporte != null &&
            reporte.gasolineraID == gasolinera.id) {
            ultimoReporte = reporte
        }
    }

    val reporte = ultimoReporte

    val coincideSaturacion = if (saturacion == "Todas") {
        true
    } else if (reporte != null &&
        esReporteReciente(reporte.fechaHora)) {

        clasificarSaturacion(reporte.vehiculosEnEspera) == saturacion
    } else {
        false
    }

    return coincideBusqueda &&
            coincideCombustible &&
            coincideEstado &&
            coincideSaturacion
}




fun registrarEvaluacion(
    listaEvaluaciones: Array<EvaluacionServicio?>,
    totalEvaluaciones: Int,
    nueva: EvaluacionServicio,
    listaGasolineras: Array<Gasolinera?>,
    totalGasolineras: Int
): Boolean {

    if (totalEvaluaciones >= listaEvaluaciones.size) {
        return false
    }


    if (nueva.atencion !in 1..5 ||
        nueva.limpieza !in 1..5 ||
        nueva.rapidez !in 1..5) {
        return false
    }


    var existeGasolinera = false

    for (i in 0 until totalGasolineras) {
        if (listaGasolineras[i]?.id == nueva.gasolineraID) {
            existeGasolinera = true
            break
        }
    }

    if (!existeGasolinera) {
        return false
    }

    val formato = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    formato.isLenient = false

    val fechaValida = try {
        val fecha = formato.parse(nueva.fecha)
        fecha != null && formato.format(fecha) == nueva.fecha
    } catch (e: ParseException) {
        false
    }

    if (!fechaValida) {
        return false
    }

    listaEvaluaciones[totalEvaluaciones] = nueva

    return true
}


fun registrarReporteSaturacion(
    listaReportes: Array<ReporteSaturacion?>,
    totalReportes: Int,
    nuevo: ReporteSaturacion,
    listaGasolineras: Array<Gasolinera?>,
    totalGasolineras: Int
): Boolean {

    if (totalReportes >= listaReportes.size) {
        return false
    }

    if (nuevo.vehiculosEnEspera < 0 ||
        nuevo.esperaMinutos < 0) {
        return false
    }

    var existeGasolinera = false

    for (i in 0 until totalGasolineras) {
        if (listaGasolineras[i]?.id == nuevo.gasolineraID) {
            existeGasolinera = true
            break
        }
    }

    if (!existeGasolinera) {
        return false
    }

    listaReportes[totalReportes] = nuevo

    return true
}



fun clasificarSaturacion(vehiculos: Int): String {

    if (vehiculos <= 2) {
        return "Baja"
    } else if (vehiculos <= 5) {
        return "Media"
    } else {
        return "Alta"
    }
}




fun eliminarEvaluacionesGasolinera(
    lista: Array<EvaluacionServicio?>,
    total: Int,
    gasolineraID: Int
): Int {

    var posicion = 0

    for (i in 0 until total) {
        val evaluacion = lista[i]

        if (evaluacion != null &&
            evaluacion.gasolineraID != gasolineraID) {

            lista[posicion] = evaluacion
            posicion++
        }
    }

    for (i in posicion until total) {
        lista[i] = null
    }

    return posicion
}



fun eliminarReportesGasolinera(
    lista: Array<ReporteSaturacion?>,
    total: Int,
    gasolineraID: Int
): Int {

    var posicion = 0

    for (i in 0 until total) {
        val reporte = lista[i]

        if (reporte != null &&
            reporte.gasolineraID != gasolineraID) {

            lista[posicion] = reporte
            posicion++
        }
    }

    for (i in posicion until total) {
        lista[i] = null
    }

    return posicion
}




fun esReporteReciente(fechaHora: String): Boolean {

    val formato = SimpleDateFormat(
        "yyyy-MM-dd HH:mm:ss",
        Locale.getDefault()
    )

    val fecha = try {
        formato.parse(fechaHora)
    } catch (e: ParseException) {
        null
    }

    if (fecha == null) {
        return false
    }

    val diferencia = System.currentTimeMillis() - fecha.time

    return diferencia in 0..3600000L
}

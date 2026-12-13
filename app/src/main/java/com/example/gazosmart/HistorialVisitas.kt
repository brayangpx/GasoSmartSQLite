package com.example.gazosmart

import com.example.gazosmart.model.VisitaGasolinera

internal val VisitaGasolinera.duracionRegistradaMs: Long?
    get() = salidaEn?.let { duracionMs(it) }

internal data class ResumenVisitasEstacion(
    val cantidad: Int,
    val ultimaDuracionMs: Long,
    val duracionHabitualMs: Long?
)

internal fun resumirVisitasPorEstacion(visitas: List<VisitaGasolinera>): Map<Int, ResumenVisitasEstacion> =
    visitas.filter { it.salidaEn != null }.groupBy { it.gasolineraID }.mapValues { (_, visitasEstacion) ->
        val ultimaVisita = visitasEstacion.maxWith(compareBy<VisitaGasolinera> { it.llegadaEn }.thenBy { it.id })
        val tiempos = visitasEstacion.mapNotNull { it.duracionRegistradaMs }.sorted()
        val centro = tiempos.size / 2
        val mediana = when {
            tiempos.size < 2 -> null
            tiempos.size % 2 == 1 -> tiempos[centro]
            else -> tiempos[centro - 1] + (tiempos[centro] - tiempos[centro - 1]) / 2
        }
        ResumenVisitasEstacion(tiempos.size, checkNotNull(ultimaVisita.duracionRegistradaMs), mediana)
    }

internal fun formatoTiempoEstacion(duracionMs: Long): String {
    val totalSegundos = duracionMs / 1_000
    val horas = totalSegundos / 3_600
    val minutos = totalSegundos / 60 % 60
    val segundos = totalSegundos % 60
    return when {
        horas > 0 -> "$horas h $minutos min"
        minutos == 0L -> "$segundos s"
        segundos == 0L -> "$minutos min"
        else -> "$minutos min $segundos s"
    }
}

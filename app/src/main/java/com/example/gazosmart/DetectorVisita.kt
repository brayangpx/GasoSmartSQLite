package com.example.gazosmart

internal data class MuestraVisita(
    val distanciaMetros: Double,
    val precisionMetros: Float,
    val tiempoMonotonoMs: Long,
    val horaMs: Long
)

internal class DetectorVisita {
    private var primera: MuestraVisita? = null
    private var ultima: MuestraVisita? = null
    private var enVisita: Boolean? = null

    fun registrar(muestra: MuestraVisita, visitaEnCurso: Boolean): Long? {
        if (enVisita != visitaEnCurso) reiniciar()
        enVisita = visitaEnCurso
        val lecturaAnterior = ultima
        if (lecturaAnterior != null && muestra.tiempoMonotonoMs <= lecturaAnterior.tiempoMonotonoMs) return null
        val precisa = muestra.precisionMetros in 0f..35f
        val corresponde = if (visitaEnCurso) {
            muestra.distanciaMetros - muestra.precisionMetros >= 90
        } else {
            muestra.distanciaMetros + muestra.precisionMetros <= 65
        }
        if (!precisa || !corresponde) {
            reiniciar()
            return null
        }

        if (lecturaAnterior == null || muestra.tiempoMonotonoMs - lecturaAnterior.tiempoMonotonoMs > 10_000) {
            primera = muestra
        }
        ultima = muestra
        val inicio = primera ?: return null
        val permanenciaMs = if (visitaEnCurso) 8_000L else 16_000L
        if (muestra.tiempoMonotonoMs - inicio.tiempoMonotonoMs < permanenciaMs) return null
        reiniciar()
        return inicio.horaMs
    }

    private fun reiniciar() {
        primera = null
        ultima = null
    }
}

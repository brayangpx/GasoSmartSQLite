package com.example.gazosmart

import com.example.gazosmart.model.VisitaGasolinera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistorialVisitasTest {
    private val minutoMs = 60_000L

    @Test
    fun resumeLasVisitasCerradasPorEstacionSinMezclarLaVisitaActiva() {
        val visitas = listOf(
            visita(1, llegadaMinutos = 20, duracionMinutos = 50),
            visita(2, llegadaMinutos = 70, duracionMinutos = 4),
            visita(1, llegadaMinutos = 90, duracionMinutos = 6),
            visita(1, llegadaMinutos = 0, duracionMinutos = 9),
            visita(1, llegadaMinutos = 120, duracionMinutos = null)
        )

        val resumen = resumirVisitasPorEstacion(visitas)
        assertEquals(ResumenVisitasEstacion(3, 6 * minutoMs, 9 * minutoMs), resumen[1])
        assertEquals(ResumenVisitasEstacion(1, 4 * minutoMs, null), resumen[2])
        assertNull(resumen[3])
    }

    @Test
    fun tomaElPuntoMedioCuandoHayDosVisitas() {
        val visitas = listOf(visita(1, 0, 8), visita(1, 15, 12))
        assertEquals(ResumenVisitasEstacion(2, 12 * minutoMs, 10 * minutoMs), resumirVisitasPorEstacion(visitas)[1])
    }

    private fun visita(gasolineraID: Int, llegadaMinutos: Int, duracionMinutos: Int?): VisitaGasolinera =
        VisitaGasolinera(
            usuarioID = 1,
            gasolineraID = gasolineraID,
            llegadaEn = llegadaMinutos * minutoMs,
            salidaEn = duracionMinutos?.let { (llegadaMinutos + it) * minutoMs }
        )
}

package com.example.gazosmart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DetectorVisitaTest {
    private fun muestra(segundos: Long, distancia: Double, precision: Float = 5f): MuestraVisita {
        val tiempoMs = segundos * 1000
        return MuestraVisita(distancia, precision, tiempoMs, 100_000 + tiempoMs)
    }

    @Test
    fun descartaPasarPorLaEstacionYRegistraLaPrimeraLecturaDeUnaLlegadaConfirmada() {
        val detector = DetectorVisita()
        assertNull(detector.registrar(muestra(0, 20.0), false))
        assertNull(detector.registrar(muestra(4, 300.0), false))
        assertNull(detector.registrar(muestra(10, 15.0), false))
        assertNull(detector.registrar(muestra(18, 15.0), false))
        assertEquals(110_000L, detector.registrar(muestra(26, 15.0), false))
    }

    @Test
    fun exigeConfirmacionDeSalidaYDescartaLecturasDeBajaPrecision() {
        val detector = DetectorVisita()
        assertNull(detector.registrar(muestra(0, 130.0), true))
        assertNull(detector.registrar(muestra(5, 140.0, 70f), true))
        assertNull(detector.registrar(muestra(12, 260.0), true))
        assertNull(detector.registrar(muestra(18, 65.0), true))
        assertNull(detector.registrar(muestra(22, 150.0), true))
        assertEquals(122_000L, detector.registrar(muestra(30, 170.0), true))
    }

    @Test
    fun unaInterrupcionDelGpsNoCuentaComoPermanencia() {
        val detector = DetectorVisita()
        assertNull(detector.registrar(muestra(0, 19.0), false))
        assertNull(detector.registrar(muestra(20, 19.0), false))
        assertNull(detector.registrar(muestra(27, 19.0), false))
        assertEquals(120_000L, detector.registrar(muestra(36, 19.0), false))
    }

}

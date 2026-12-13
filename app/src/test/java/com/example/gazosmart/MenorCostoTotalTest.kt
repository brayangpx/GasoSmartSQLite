package com.example.gazosmart

import com.example.gazosmart.model.Gasolinera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MenorCostoTotalTest {
    private val cerca = Gasolinera(id = 1, nombre = "Cerca", precioRegular = 24.0, latitud = 20.01, longitud = -100.0)
    private val barata = cerca.copy(id = 2, nombre = "Barata", precioRegular = 23.0, latitud = 20.02)
    private val origen = PuntoRuta(20.0, -100.0)

    @Test
    fun alCambiarLitrosPuedeCambiarLaEstacionMasEconomica() {
        val candidatas = candidatasCosto(listOf(cerca, barata), origen, "Regular", 10.0)
        val distancias = DistanciasPorCarretera(null, listOf(1.0, 7.0), null)

        val pocaCarga = checkNotNull(compararCostosConDistancias(candidatas, distancias, 10.0, 12.0))
        assertEquals(cerca.id, pocaCarga.recomendada.gasolinera.id)

        val cargaGrande = checkNotNull(compararCostosConDistancias(candidatas, distancias, 25.0, 12.0))
        assertEquals(listOf(barata.id, cerca.id), cargaGrande.estaciones.map { it.gasolinera.id })
        assertEquals(575.0, cargaGrande.recomendada.cargaMxn, 0.001)
        assertEquals(14.0, cargaGrande.recomendada.trasladoMxn, 0.001)
        assertEquals(589.0, cargaGrande.recomendada.totalMxn, 0.001)
        assertEquals(13.0, cargaGrande.ahorroMxn, 0.001)
    }

    @Test
    fun conDestinoComparaElDesvioRestandoLaRutaDirecta() {
        val candidatas = candidatasCosto(listOf(cerca, barata), origen, "Regular", 10.0)
        val distancias = DistanciasPorCarretera(20.0, listOf(2.0, 6.0), listOf(28.0, 15.0))
        val comparacion = checkNotNull(compararCostosConDistancias(candidatas, distancias, 10.0, 12.0))
        val recomendacion = comparacion.recomendada

        assertEquals(barata.id, recomendacion.gasolinera.id)
        assertEquals(1.0, recomendacion.kilometros, 0.0)
        assertEquals(230.0 + 23.0 / 12.0, recomendacion.totalMxn, 0.001)
    }

    @Test
    fun noUsaEstacionesFueraDelRadioNiTramosSinRuta() {
        val lejos = cerca.copy(id = 3, latitud = 21.0, precioRegular = 1.0)
        val sinPrecioConfirmado = cerca.copy(id = 4, preciosPorConfirmar = "Regular")
        val candidatas = candidatasCosto(listOf(cerca, barata, lejos, sinPrecioConfirmado), origen, "Regular", 10.0)
        assertEquals(listOf(cerca.id, barata.id), candidatas.map { it.gasolinera.id })

        val distancias = DistanciasPorCarretera(20.0, listOf(2.0, null), listOf(null, 15.0))
        assertNull(compararCostosConDistancias(candidatas, distancias, 20.0, 12.0))
    }

    @Test
    fun comparaElPrecioDelCombustibleSeleccionado() {
        val conDiesel = cerca.copy(precioDiesel = 26.0)
        val candidatas = candidatasCosto(listOf(conDiesel, barata), origen, "Diésel", 10.0)

        val unica = candidatas.single()
        assertEquals(conDiesel.id, unica.gasolinera.id)
        assertEquals(26.0, unica.precio, 0.0)
    }
}

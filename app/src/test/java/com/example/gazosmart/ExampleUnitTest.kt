package com.example.gazosmart

import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.Vehiculo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun seleccionaPorMenorPrecioEnZonaCercanaYPorMenorDistancia() {
        val latOrigen = 20.6736
        val lonOrigen = -103.3440

        val muyCercaMasCara = Gasolinera(
            id = 1,
            nombre = "Estación Muy Cercana",
            precioRegular = 24.90,
            latitud = 20.6750,
            longitud = -103.3440,
            permiso = "PL/1/EXP/ES/2020"
        )
        val cercanaBarata = Gasolinera(
            id = 2,
            nombre = "Estación Cercana Económica",
            precioRegular = 22.80,
            latitud = 20.7000,
            longitud = -103.3440,
            permiso = "PL/2/EXP/ES/2020"
        )
        val lejanaAunMasBarata = Gasolinera(
            id = 3,
            nombre = "Estación Otra Ciudad",
            precioRegular = 21.50,
            latitud = 21.2000,
            longitud = -103.3440
        )

        val lista = listOf(muyCercaMasCara, cercanaBarata, lejanaAunMasBarata)

        val porPrecio = seleccionarEstacionPorPrioridad(
            lista = lista,
            latUsuario = latOrigen,
            lonUsuario = lonOrigen,
            combustible = "Regular",
            prioridad = "Menor precio",
            radioBusquedaKm = 10.0
        )
        assertNotNull(porPrecio)
        assertEquals(2, porPrecio!!.gasolinera.id)
        assertTrue(porPrecio.dentroDeZonaCercana)

        val porDistancia = seleccionarEstacionPorPrioridad(
            lista = lista,
            latUsuario = latOrigen,
            lonUsuario = lonOrigen,
            combustible = "Regular",
            prioridad = "Menor distancia",
            radioBusquedaKm = 10.0
        )
        assertNotNull(porDistancia)
        assertEquals(1, porDistancia!!.gasolinera.id)
    }

    @Test
    fun lasRecomendacionesConUbicacionSoloAmplianElRadioSiSeSolicita() {
        val estacion = Gasolinera(
            id = 1,
            nombre = "Estación a 15 km",
            latitud = 20.81,
            longitud = -103.344,
            precioRegular = 22.80,
            distanciaDesvioIdaKm = 1.0
        )
        val lista = listOf(estacion)
        for (criterio in listOf("Menor precio", "Menor distancia")) {
            assertNull(seleccionarEstacionPorPrioridad(lista, 20.6736, -103.344, "Regular", criterio, 10.0))
            assertNull(obtenerRecomendacion(
                lista, emptyList(), emptyList(), criterio, "Regular", 0.0, 0.0, 20.6736, -103.344, 10.0
            ))
            val ampliada = seleccionarEstacionPorPrioridad(lista, 20.6736, -103.344, "Regular", criterio, 25.0)
            assertEquals(estacion, ampliada?.gasolinera)
        }
    }

    @Test
    fun estimaConsumoYCostoConVehiculoActivo() {
        val traslado = estimarTraslado(
            distanciaIdaKm = 15.0,
            rendimientoKmPorLitro = 15.0,
            precioPorLitro = 23.50
        )
        assertNotNull(traslado)
        assertEquals(1.0, traslado!!.litrosEstimados, 0.001)
        assertEquals(23.50, traslado.costoEstimadoMxn!!, 0.001)
    }

    @Test
    fun validaVehiculosPreferenciasYCoordenadas() {
        val autoValido = Vehiculo(nombre = "Mi Versa", tipo = "Automóvil", rendimientoKmPorLitro = 14.5)
        val autoInvalido = Vehiculo(nombre = "", tipo = "Automóvil", rendimientoKmPorLitro = -5.0)
        assertTrue(validarVehiculo(autoValido))
        assertFalse(validarVehiculo(autoInvalido))

        assertTrue(validarPreferencias(PreferenciasUsuario(combustibleHabitual = "Premium", prioridadBusqueda = "Menor distancia")))
        assertFalse(validarPreferencias(PreferenciasUsuario(combustibleHabitual = "Turbosina")))

        assertTrue(validarCoordenadas(19.4326, -99.1332))
        assertFalse(validarCoordenadas(19.4326, null))
        assertFalse(validarCoordenadas(120.0, -99.0))
    }

    @Test
    fun generaGuionAmigableEnEspanolParaElConductor() {
        assertEquals("23 pesos con 50 centavos", precioEnPalabras(23.50))
        assertEquals("24 pesos", precioEnPalabras(24.00))

        val estacionManual = Gasolinera(
            id = 7,
            nombre = "Gasolinera El Camino",
            marca = "Pemex",
            direccion = "Av. Juárez 100",
            municipio = "Guadalajara",
            precioRegular = 23.50,
            latitud = 20.67,
            longitud = -103.35
        )
        val vehiculo = Vehiculo(id = 1, nombre = "Versa", tipo = "Automóvil", rendimientoKmPorLitro = 14.0, activo = true)

        val platica = armarPlaticaGasolinera(
            gasolinera = estacionManual,
            combustiblePreferido = "Regular",
            distanciaKm = 2.8,
            vehiculoActivo = vehiculo
        )
        assertTrue(platica.contains("Gasolinera El Camino"))
        assertTrue(platica.contains("información no verificada"))
        assertTrue(platica.contains("23 pesos con 50 centavos"))
        assertTrue(platica.contains("Versa"))

        val fragmentos = dividirTextoParaVoz(platica, maxLargo = 165)
        assertTrue(fragmentos.isNotEmpty())
        assertTrue(fragmentos.all { it.length <= 165 })
    }
}

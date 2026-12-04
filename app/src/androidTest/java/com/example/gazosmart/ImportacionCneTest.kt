package com.example.gazosmart

import android.util.Xml
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.gazosmart.data.CombustibleCne
import com.example.gazosmart.data.EstacionCne
import com.example.gazosmart.data.GasoSmartDatabase
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.data.PreciosEstacionCne
import com.example.gazosmart.data.leerEstaciones
import com.example.gazosmart.data.leerPrecios
import com.example.gazosmart.data.vincularPorPermiso
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.io.StringReader
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ImportacionCneTest {
    @Test
    fun cruzaLosXmlYConservaValoresEnConflicto() {
        val catalogo = leerEstaciones(parser("""
            <places>
                <place place_id="45">
                    <name>Estación &amp; Compañía</name>
                    <cre_id>PL/45/EXP/ES/2015</cre_id>
                    <location><x>-99.13</x><y>19.43</y></location>
                </place>
            </places>
        """))
        val precios = leerPrecios(parser("""
            <places>
                <place place_id="45">
                    <gas_price type="regular">23.10</gas_price>
                    <gas_price type="premium">25.00</gas_price>
                    <gas_price type="diesel">no disponible</gas_price>
                </place>
                <place place_id="45">
                    <gas_price type="regular">23.50</gas_price>
                    <gas_price type="premium">25.0</gas_price>
                </place>
                <place place_id="999"><gas_price type="regular">10.00</gas_price></place>
            </places>
        """))
        val resultado = vincularPorPermiso(catalogo, precios).single()
        assertEquals(EstacionCne("PL/45/EXP/ES/2015", "Estación & Compañía", 19.43, -99.13), resultado.estacion)
        assertEquals(setOf(23.10, 23.50), resultado.precios[CombustibleCne.REGULAR])
        assertEquals(setOf(25.0), resultado.precios[CombustibleCne.PREMIUM])
        assertNull(resultado.precios[CombustibleCne.DIESEL])
    }

    @Test
    fun actualizaSinDuplicarYReabreLaBaseSinInternet() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val nombreDb = "prueba-cne-${UUID.randomUUID()}.db"
        suspend fun <T> conBase(bloque: suspend (GasoSmartDatabase) -> T): T {
            val db = Room.databaseBuilder(contexto, GasoSmartDatabase::class.java, nombreDb).build()
            return try {
                bloque(db)
            } finally {
                db.close()
            }
        }

        val estacion = EstacionCne("PL/45/EXP/ES/2015", "Estación CNE", 19.43, -99.13)
        var precios = mapOf(CombustibleCne.REGULAR to setOf(23.1))
        val sinInternet: suspend () -> List<PreciosEstacionCne> = { throw IOException("Sin Internet") }
        try {
            val idImportada = conBase { db ->
                val repo = GasolineraRepository(db) { listOf(PreciosEstacionCne(estacion, precios)) }
                assertEquals(1, repo.actualizarPrecios().estaciones)
                val gasolinera = repo.observarDatos().first().gasolineras.single()
                assertNull(gasolinera.distanciaDesvioIdaKm)
                assertTrue(compararCostos(listOf(gasolinera), "Regular", 20.0, 12.0).isEmpty())

                repo.guardarGasolinera(gasolinera.copy(municipio = "Municipio local", distanciaDesvioIdaKm = 2.0))
                repo.guardarEvaluacion(EvaluacionServicio(
                    gasolineraID = gasolinera.id, atencion = 4, limpieza = 5, rapidez = 4, fecha = "2026-12-01"
                ))
                repo.guardarReporte(ReporteSaturacion(
                    gasolineraID = gasolinera.id, vehiculosEnEspera = 3,
                    esperaMinutos = 5, fechaHora = "2026-12-01 15:00:00"
                ))

                precios = mapOf(CombustibleCne.REGULAR to setOf(24.75))
                repo.actualizarPrecios()
                assertEquals(24.75, repo.observarDatos().first().gasolineras.single().precioRegular)

                precios = mapOf(
                    CombustibleCne.REGULAR to setOf(24.0, 24.5),
                    CombustibleCne.PREMIUM to setOf(0.01)
                )
                assertEquals(1, repo.actualizarPrecios().estacionesConPreciosPorConfirmar)
                gasolinera.id
            }

            conBase { db ->
                val repo = GasolineraRepository(db, descargar = sinInternet)
                val guardados = repo.observarDatos().first()
                val gasolinera = guardados.gasolineras.single()
                assertEquals(idImportada, gasolinera.id)
                assertEquals("Municipio local", gasolinera.municipio)
                assertEquals(2.0, gasolinera.distanciaDesvioIdaKm)
                assertEquals(24.75, gasolinera.precioRegular)
                assertNull(gasolinera.precioPremium)
                assertEquals("Regular, Premium", gasolinera.preciosPorConfirmar)
                assertNull(precioCombustible(gasolinera, "Regular"))
                assertEquals(idImportada, guardados.evaluaciones.single().gasolineraID)
                assertEquals(idImportada, guardados.reportes.single().gasolineraID)
                try {
                    repo.actualizarPrecios()
                    fail("La descarga debía fallar")
                } catch (_: IOException) {
                    assertEquals(guardados, repo.observarDatos().first())
                }
            }
        } finally {
            contexto.deleteDatabase(nombreDb)
        }
    }

    private fun parser(xml: String) = Xml.newPullParser().apply {
        setInput(StringReader(xml.trimIndent()))
    }
}

package com.example.gazosmart

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.gazosmart.data.GasoSmartDatabase
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.Vehiculo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class VisitasGasolineraTest {
    @Test
    fun conservaLaVisitaAlReabrirYAislaLosDatosDeCadaPerfil() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val nombreDb = "prueba-visitas-${UUID.randomUUID()}.db"
        suspend fun <T> conBase(operacion: suspend (GasoSmartDatabase) -> T): T {
            val db = Room.databaseBuilder(contexto, GasoSmartDatabase::class.java, nombreDb).build()
            try {
                return operacion(db)
            } finally {
                db.close()
            }
        }

        val llegada = 1_800_000_000_000L
        val salida = llegada + 7 * 60_000L + 30_000L
        try {
            val otroPerfil = conBase { db ->
                val repo = GasolineraRepository(db, descargar = { emptyList() })
                val estacion = Gasolinera(
                    nombre = "Estación Centro",
                    direccion = "Calle 1",
                    municipio = "Querétaro",
                    precioRegular = 23.0,
                    latitud = 20.59,
                    longitud = -100.39
                )
                repo.guardarGasolinera(estacion)
                repo.guardarGasolinera(estacion.copy(nombre = "Estación Norte"))
                val inicial = repo.observarDatos().first()
                val primerPerfil = inicial.usuarioActivo.id
                val (primera, segunda) = inicial.gasolineras
                repo.guardarVehiculo(Vehiculo(nombre = "Mi coche", tipo = "Automóvil", rendimientoKmPorLitro = 15.0))
                repo.guardarPreferencias(inicial.preferencias.copy(combustibleHabitual = "Premium"))
                repo.iniciarVisita(primerPerfil, primera.id, llegada)
                val visita = checkNotNull(repo.observarDatos().first().visitaActiva)
                assertTrue(runCatching { repo.iniciarVisita(primerPerfil, segunda.id, llegada) }
                    .exceptionOrNull() is IllegalArgumentException)

                repo.guardarPerfil("Otro conductor")
                val otro = repo.observarDatos().first()
                assertNull(otro.vehiculoActivo)
                assertTrue(otro.visitas.isEmpty())
                assertEquals("Regular", otro.preferencias.combustibleHabitual)
                assertTrue(runCatching { repo.finalizarVisita(otro.usuarioActivo.id, visita.id, salida) }
                    .exceptionOrNull() is IllegalArgumentException)
                repo.iniciarVisita(otro.usuarioActivo.id, segunda.id, llegada + 1000)
                repo.cambiarPerfil(primerPerfil)
                otro.usuarioActivo.id
            }

            conBase { db ->
                val repo = GasolineraRepository(db, descargar = { emptyList() })
                val datos = repo.observarDatos().first()
                val visita = checkNotNull(datos.visitaActiva)
                assertEquals("Mi perfil", datos.usuarioActivo.alias)
                assertEquals("Mi coche", datos.vehiculoActivo?.nombre)
                assertEquals("Premium", datos.preferencias.combustibleHabitual)
                assertEquals(llegada, visita.llegadaEn)
                assertEquals(450_000L, visita.duracionMs(salida))

                repo.finalizarVisita(datos.usuarioActivo.id, visita.id, salida)
                val despues = repo.observarDatos().first()
                assertNull(despues.visitaActiva)
                assertEquals(salida, despues.visitas.single().salidaEn)
                assertEquals(450_000L, despues.visitas.single().duracionMs(salida + 60_000))
                assertTrue(runCatching { repo.finalizarVisita(datos.usuarioActivo.id, visita.id, salida + 60_000) }
                    .exceptionOrNull() is IllegalArgumentException)

                repo.cambiarPerfil(otroPerfil)
                assertEquals(llegada + 1000, repo.observarDatos().first().visitaActiva?.llegadaEn)
            }
        } finally {
            contexto.deleteDatabase(nombreDb)
        }
    }
}

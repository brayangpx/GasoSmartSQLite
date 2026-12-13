package com.example.gazosmart

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.gazosmart.data.GasoSmartDatabase
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.model.DestinoViaje
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DestinosViajeTest {
    @Test
    fun guardaFavoritosPorPerfilYReemplazaElDestinoTemporal() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(contexto, GasoSmartDatabase::class.java).build()
        try {
            val repositorio = GasolineraRepository(db, descargar = { emptyList() })
            val perfil = repositorio.observarDatos().first().usuarioActivo.id
            val trabajo = DestinoViaje(
                usuarioID = perfil, nombre = "Trabajo", direccion = "Oficina",
                latitud = 20.01, longitud = -100.0, favorito = true, activo = true
            )
            repositorio.guardarDestino(trabajo)
            val favorito = checkNotNull(repositorio.observarDatos().first().destinoActivo)

            repositorio.guardarDestino(trabajo.copy(nombre = "Cita", direccion = "Clínica", favorito = false))
            assertEquals("Cita", repositorio.observarDatos().first().destinoActivo?.nombre)

            repositorio.elegirDestino(perfil, favorito.id)
            val seleccion = repositorio.observarDatos().first()
            assertEquals(favorito.id, seleccion.destinoActivo?.id)
            assertEquals(listOf(favorito.id), seleccion.destinos.map { it.id })

            repositorio.guardarDestino(favorito.copy(nombre = "Oficina", activo = false))
            assertEquals("Oficina", repositorio.observarDatos().first().destinoActivo?.nombre)

            repositorio.guardarPerfil("Otro perfil")
            assertTrue(repositorio.observarDatos().first().destinos.isEmpty())

            repositorio.cambiarPerfil(perfil)
            repositorio.elegirDestino(perfil)
            val sinDestino = repositorio.observarDatos().first()
            assertNull(sinDestino.destinoActivo)
            assertEquals("Oficina", sinDestino.destinos.single().nombre)

            repositorio.eliminarDestino(favorito)
            assertTrue(repositorio.observarDatos().first().destinos.isEmpty())
        } finally {
            db.close()
        }
    }
}

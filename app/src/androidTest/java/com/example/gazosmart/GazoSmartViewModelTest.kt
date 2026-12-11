package com.example.gazosmart

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.gazosmart.data.GasoSmartDatabase
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.model.Gasolinera
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GazoSmartViewModelTest {
    @Test
    fun elCatalogoReflejaElRegistroLaEdicionYLaEliminacion() = runBlocking {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        val base = Room.inMemoryDatabaseBuilder(contexto, GasoSmartDatabase::class.java).build()
        val store = ViewModelStore()
        try {
            val modelo = withContext(Dispatchers.Main) {
                val repositorio = GasolineraRepository(base, descargar = { emptyList() })
                val factory = viewModelFactory { initializer { GazoSmartViewModel(repositorio) } }
                ViewModelProvider(store, factory)[GazoSmartViewModel::class.java]
            }
            withTimeout(10_000) {
                val inicio = modelo.estado.first { it.datos != null }
                assertTrue(checkNotNull(inicio.datos).gasolineras.isEmpty())

                val nueva = Gasolinera(
                    nombre = "Estación de prueba",
                    direccion = "Av. Juárez 100",
                    municipio = "Guadalajara",
                    precioRegular = 23.50
                )
                withContext(Dispatchers.Main) { modelo.guardarGasolinera(nueva) }
                val registrada = modelo.estado.first {
                    it.resultadoGuardado?.accion == AccionGuardada.GASOLINERA_REGISTRADA
                }
                assertEquals("Gasolinera manual registrada", registrada.resultadoGuardado?.mensaje)
                val catalogo = modelo.estado.first { it.datos?.gasolineras?.size == 1 }
                val gasolinera = checkNotNull(catalogo.datos).gasolineras.single()

                withContext(Dispatchers.Main) {
                    modelo.atenderResultado(checkNotNull(registrada.resultadoGuardado))
                    modelo.guardarGasolinera(gasolinera.copy(precioRegular = 24.0))
                }
                val editada = modelo.estado.first {
                    it.resultadoGuardado?.accion == AccionGuardada.GASOLINERA_EDITADA &&
                        it.datos?.gasolineras?.singleOrNull()?.precioRegular == 24.0
                }
                assertEquals(gasolinera.id, editada.resultadoGuardado?.gasolineraId)

                withContext(Dispatchers.Main) {
                    modelo.atenderResultado(checkNotNull(editada.resultadoGuardado))
                    modelo.eliminarGasolinera(gasolinera.id)
                }
                val eliminada = modelo.estado.first {
                    it.resultadoGuardado?.accion == AccionGuardada.GASOLINERA_ELIMINADA &&
                        it.datos?.gasolineras?.isEmpty() == true
                }
                assertEquals("Gasolinera eliminada", eliminada.resultadoGuardado?.mensaje)
            }
        } finally {
            withContext(Dispatchers.Main) { store.clear() }
            base.close()
        }
    }
}

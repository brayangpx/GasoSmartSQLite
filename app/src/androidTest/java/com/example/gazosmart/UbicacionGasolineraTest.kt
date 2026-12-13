package com.example.gazosmart

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.gazosmart.data.CatalogoMunicipios
import com.example.gazosmart.data.CombustibleCne
import com.example.gazosmart.data.EstacionCne
import com.example.gazosmart.data.GasoSmartDatabase
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.data.PreciosEstacionCne
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.Vehiculo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class UbicacionGasolineraTest {
    @Test
    fun migraLaBaseDesdeV1YCompletaElMunicipioSinBorrarDatosLocales() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val nombreDb = "prueba-municipio-${UUID.randomUUID()}.db"
        val permiso = "PL/658/EXP/ES/2015"
        crearBaseAnterior(contexto, nombreDb, permiso)

        val db = Room.databaseBuilder(contexto, GasoSmartDatabase::class.java, nombreDb)
            .addMigrations(
                GasoSmartDatabase.MIGRACION_1_2, GasoSmartDatabase.MIGRACION_2_3,
                GasoSmartDatabase.MIGRACION_3_4, GasoSmartDatabase.MIGRACION_4_5, GasoSmartDatabase.MIGRACION_5_6
            )
            .build()
        try {
            val repositorio = GasolineraRepository(
                db = db,
                cargarMunicipios = CatalogoMunicipios(contexto)::cargar,
                descargar = {
                    listOf(
                        PreciosEstacionCne(
                            EstacionCne(permiso, "Estación CNE", 32.47641, -116.9214),
                            mapOf(CombustibleCne.REGULAR to setOf(23.75))
                        )
                    )
                }
            )
            repositorio.completarMunicipiosGuardados()
            val datos = repositorio.observarDatos().first()
            val importada = datos.gasolineras.first { it.permiso == permiso }
            assertEquals(29, importada.id)
            assertEquals(21.5, importada.precioRegular)
            assertEquals(3.0, importada.distanciaDesvioIdaKm)
            assertEquals("Tijuana", importada.municipio)
            assertEquals("Baja California", importada.entidadFederativa)
            assertEquals(29, datos.evaluaciones.single().gasolineraID)
            assertTrue(coincideBusqueda(importada, "tijuana"))
            assertTrue(coincideBusqueda(datos.gasolineras.first { it.id == 30 }, "queretaro"))

            val manual = datos.gasolineras.first { it.id == 30 }
            repositorio.guardarGasolinera(
                manual.copy(
                    precioRegular = 22.40,
                    latitud = 20.5888,
                    longitud = -100.3899,
                    fotoUri = "/interno/foto_manual.jpg"
                )
            )

            repositorio.actualizarPrecios()
            val actualizadaApi = repositorio.observarDatos().first().gasolineras.first { it.id == 29 }
            assertEquals("Tijuana", actualizadaApi.municipio)
            assertEquals("Baja California", actualizadaApi.entidadFederativa)
            assertEquals(23.75, actualizadaApi.precioRegular)

            val recomendacion = checkNotNull(
                obtenerRecomendacion(
                    listOf(actualizadaApi), emptyList(), emptyList(),
                    "Menor costo total", "Regular", 20.0, 10.0
                )
            )
            assertEquals(importada.id, recomendacion.gasolineras.single().id)
        } finally {
            db.close()
            contexto.deleteDatabase(nombreDb)
        }
    }

    @Test
    fun migraDesdeV4ConservandoElVehiculoYLaVisita() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val nombreDb = "prueba-migracion-destinos-${UUID.randomUUID()}.db"
        crearBaseAnterior(contexto, nombreDb, "PL/658/EXP/ES/2015", version = 4)
        val db = Room.databaseBuilder(contexto, GasoSmartDatabase::class.java, nombreDb)
            .addMigrations(GasoSmartDatabase.MIGRACION_4_5, GasoSmartDatabase.MIGRACION_5_6)
            .build()
        try {
            val repositorio = GasolineraRepository(db, descargar = { emptyList() })
            val datos = repositorio.observarDatos().first()
            val auto = checkNotNull(datos.vehiculoActivo)
            assertEquals("Auto de prueba", auto.nombre)
            assertNull(auto.litrosHabituales)
            assertEquals(29, datos.visitas.single().gasolineraID)
            assertTrue(datos.destinos.isEmpty())

            repositorio.guardarVehiculo(auto.copy(litrosHabituales = 25.5))
            assertEquals(25.5, repositorio.observarDatos().first().vehiculoActivo?.litrosHabituales)
        } finally {
            db.close()
            contexto.deleteDatabase(nombreDb)
        }
    }

    @Test
    fun migraDesdeV5YUsaElCombustibleDelVehiculoActivo() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val nombreDb = "prueba-migracion-combustible-${UUID.randomUUID()}.db"
        crearBaseAnterior(contexto, nombreDb, "PL/658/EXP/ES/2015", version = 5)
        val db = Room.databaseBuilder(contexto, GasoSmartDatabase::class.java, nombreDb)
            .addMigrations(GasoSmartDatabase.MIGRACION_5_6)
            .build()
        try {
            val repositorio = GasolineraRepository(db, descargar = { emptyList() })
            val inicial = repositorio.observarDatos().first()
            val auto = checkNotNull(inicial.vehiculoActivo)
            assertNull(auto.combustible)
            assertEquals(25.5, auto.litrosHabituales)
            assertEquals("Trabajo", inicial.destinoActivo?.nombre)
            assertEquals("Premium", inicial.combustibleActual)

            repositorio.guardarVehiculo(Vehiculo(
                nombre = "Camioneta", tipo = "Pick-up / Carga", rendimientoKmPorLitro = 12.0,
                activo = true, combustible = "Diésel"
            ))
            assertEquals("Diésel", repositorio.observarDatos().first().combustibleActual)

            repositorio.guardarVehiculo(auto.copy(combustible = "Regular"))
            assertEquals("Regular", repositorio.observarDatos().first().combustibleActual)

            for (vehiculo in repositorio.observarDatos().first().vehiculos) repositorio.eliminarVehiculo(vehiculo.id)
            assertEquals("Premium", repositorio.observarDatos().first().combustibleActual)
        } finally {
            db.close()
            contexto.deleteDatabase(nombreDb)
        }
    }

    @Test
    fun migraLosVehiculosYPreferenciasDeV3AlPerfilInicial() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val nombreDb = "prueba-perfil-${UUID.randomUUID()}.db"
        crearBaseAnterior(contexto, nombreDb, "PL/658/EXP/ES/2015", version = 3)
        val db = Room.databaseBuilder(contexto, GasoSmartDatabase::class.java, nombreDb)
            .addMigrations(GasoSmartDatabase.MIGRACION_3_4, GasoSmartDatabase.MIGRACION_4_5, GasoSmartDatabase.MIGRACION_5_6)
            .build()
        try {
            val datos = GasolineraRepository(db, descargar = { emptyList() }).observarDatos().first()
            assertEquals("Mi perfil", datos.usuarioActivo.alias)
            assertEquals(1, datos.usuarioActivo.id)
            assertEquals(7, datos.vehiculos.single().id)
            assertEquals(1, datos.vehiculos.single().usuarioID)
            assertEquals("Auto de prueba", datos.vehiculoActivo?.nombre)
            assertEquals("Premium", datos.preferencias.combustibleHabitual)
            assertEquals("Menor distancia", datos.preferencias.prioridadBusqueda)
            assertEquals(15.0, datos.preferencias.radioBusquedaKm, 0.0)
            assertFalse(datos.preferencias.vozAutomatica)
            assertEquals(2, datos.gasolineras.size)
            assertEquals(29, datos.evaluaciones.single().gasolineraID)
        } finally {
            db.close()
            contexto.deleteDatabase(nombreDb)
        }
    }

    @Test
    fun buscaSoloPorNombreOMunicipio() {
        val gasolinera = Gasolinera(
            nombre = "Estación Hipódromo",
            municipio = "Tijuana",
            entidadFederativa = "Baja California",
            permiso = "PL/658/EXP/ES/2015"
        )
        assertTrue(coincideBusqueda(gasolinera, "hipodromo"))
        assertTrue(coincideBusqueda(gasolinera, "TIJUANA"))
        assertFalse(coincideBusqueda(gasolinera, "Baja California"))
        assertFalse(coincideBusqueda(gasolinera, "PL/658"))
    }

    private fun crearBaseAnterior(contexto: Context, nombre: String, permiso: String, version: Int = 1) {
        val recurso = "com.example.gazosmart.data.GasoSmartDatabase/$version.json"
        val archivo = InstrumentationRegistry.getInstrumentation().context.assets.open(recurso)
        val esquema = archivo.bufferedReader().use {
            JSONObject(it.readText()).getJSONObject("database")
        }
        contexto.openOrCreateDatabase(nombre, Context.MODE_PRIVATE, null).use { db ->
            val tablas = esquema.getJSONArray("entities")
            for (i in 0 until tablas.length()) {
                val tabla = tablas.getJSONObject(i)
                val nombreTabla = tabla.getString("tableName")
                db.execSQL(tabla.getString("createSql").replace("\${TABLE_NAME}", nombreTabla))
                val indices = tabla.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    val sql = indices.getJSONObject(j).getString("createSql")
                    db.execSQL(sql.replace("\${TABLE_NAME}", nombreTabla))
                }
            }
            val consultas = esquema.getJSONArray("setupQueries")
            for (i in 0 until consultas.length()) db.execSQL(consultas.getString(i))
            db.execSQL(
                "INSERT INTO gasolineras (id, nombre, marca, direccion, municipio, permiso, " +
                    "activa, preciosPorConfirmar, precioRegular, distanciaDesvioIdaKm) " +
                    "VALUES (29, 'CNE', '', '', '', ?, 1, '', 21.5, 3)",
                arrayOf(permiso)
            )
            db.execSQL(
                "INSERT INTO gasolineras (id, nombre, marca, direccion, municipio, activa, preciosPorConfirmar) " +
                    "VALUES (30, 'Manual', '', 'Calle 1', 'Querétaro', 1, '')"
            )
            db.execSQL(
                "INSERT INTO evaluaciones_servicio (gasolineraID, atencion, limpieza, rapidez, comentario, fecha) " +
                    "VALUES (29, 4, 5, 4, '', '2026-12-02')"
            )
            if (version == 3) {
                db.execSQL(
                    "INSERT INTO vehiculos (id, nombre, tipo, rendimientoKmPorLitro, activo) " +
                        "VALUES (7, 'Auto de prueba', 'Auto', 17.0, 1)"
                )
                db.execSQL(
                    "INSERT INTO preferencias_usuario (id, combustibleHabitual, prioridadBusqueda, radioBusquedaKm, vozAutomatica) " +
                        "VALUES (1, 'Premium', 'Menor distancia', 15.0, 0)"
                )
            }
            if (version >= 4) {
                db.execSQL("INSERT INTO usuarios (id, alias, activo) VALUES (1, 'Mi perfil', 1)")
                db.execSQL(
                    "INSERT INTO vehiculos (nombre, tipo, rendimientoKmPorLitro, activo, usuarioID) " +
                        "VALUES ('Auto de prueba', 'Auto', 17.0, 1, 1)"
                )
                db.execSQL(
                    "INSERT INTO visitas_gasolinera (usuarioID, gasolineraID, llegadaEn, salidaEn) " +
                        "VALUES (1, 29, 1000, 1200)"
                )
            }
            if (version == 5) {
                db.execSQL("UPDATE vehiculos SET litrosHabituales = 25.5")
                db.execSQL(
                    "INSERT INTO preferencias_usuario (usuarioID, combustibleHabitual, prioridadBusqueda, radioBusquedaKm, vozAutomatica) " +
                        "VALUES (1, 'Premium', 'Menor distancia', 15.0, 0)"
                )
                db.execSQL(
                    "INSERT INTO destinos_viaje (usuarioID, nombre, direccion, latitud, longitud, favorito, activo) " +
                        "VALUES (1, 'Trabajo', 'Oficina', 20.0, -100.0, 1, 1)"
                )
            }
            db.version = version
        }
    }
}

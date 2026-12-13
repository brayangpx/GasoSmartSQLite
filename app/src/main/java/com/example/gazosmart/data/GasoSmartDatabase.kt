package com.example.gazosmart.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.model.Usuario
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.model.VisitaGasolinera

@Database(
    entities = [
        Gasolinera::class,
        EvaluacionServicio::class,
        ReporteSaturacion::class,
        Vehiculo::class,
        PreferenciasUsuario::class,
        Usuario::class,
        VisitaGasolinera::class,
        DestinoViaje::class
    ],
    version = 6,
    exportSchema = true
)
abstract class GasoSmartDatabase : RoomDatabase() {
    abstract fun gasolineras(): GasolineraDao
    abstract fun evaluaciones(): EvaluacionServicioDao
    abstract fun reportes(): ReporteSaturacionDao
    abstract fun vehiculos(): VehiculoDao
    abstract fun preferencias(): PreferenciasDao
    abstract fun usuarios(): UsuarioDao
    abstract fun visitas(): VisitaGasolineraDao
    abstract fun destinos(): DestinoViajeDao

    companion object {
        internal val MIGRACION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gasolineras ADD COLUMN entidadFederativa TEXT NOT NULL DEFAULT ''")
            }
        }

        internal val MIGRACION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gasolineras ADD COLUMN fotoUri TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `vehiculos` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`nombre` TEXT NOT NULL, " +
                        "`tipo` TEXT NOT NULL, " +
                        "`rendimientoKmPorLitro` REAL NOT NULL, " +
                        "`activo` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `preferencias_usuario` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`combustibleHabitual` TEXT NOT NULL, " +
                        "`prioridadBusqueda` TEXT NOT NULL, " +
                        "`radioBusquedaKm` REAL NOT NULL, " +
                        "`vozAutomatica` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        internal val MIGRACION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE usuarios (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        alias TEXT NOT NULL,
                        activo INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT INTO usuarios (id, alias, activo) VALUES (1, 'Mi perfil', 1)")

                db.execSQL(
                    """
                    CREATE TABLE vehiculos_con_usuario (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        nombre TEXT NOT NULL,
                        tipo TEXT NOT NULL,
                        rendimientoKmPorLitro REAL NOT NULL,
                        activo INTEGER NOT NULL,
                        usuarioID INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO vehiculos_con_usuario (id, nombre, tipo, rendimientoKmPorLitro, activo, usuarioID)
                    SELECT id, nombre, tipo, rendimientoKmPorLitro, activo, 1 FROM vehiculos
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE vehiculos")
                db.execSQL("ALTER TABLE vehiculos_con_usuario RENAME TO vehiculos")
                db.execSQL("CREATE INDEX index_vehiculos_usuarioID ON vehiculos(usuarioID)")

                db.execSQL(
                    """
                    CREATE TABLE preferencias_con_usuario (
                        usuarioID INTEGER NOT NULL PRIMARY KEY REFERENCES usuarios(id) ON DELETE CASCADE,
                        combustibleHabitual TEXT NOT NULL,
                        prioridadBusqueda TEXT NOT NULL,
                        radioBusquedaKm REAL NOT NULL,
                        vozAutomatica INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO preferencias_con_usuario
                        (usuarioID, combustibleHabitual, prioridadBusqueda, radioBusquedaKm, vozAutomatica)
                    SELECT id, combustibleHabitual, prioridadBusqueda, radioBusquedaKm, vozAutomatica
                    FROM preferencias_usuario WHERE id = 1
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE preferencias_usuario")
                db.execSQL("ALTER TABLE preferencias_con_usuario RENAME TO preferencias_usuario")

                db.execSQL(
                    """
                    CREATE TABLE visitas_gasolinera (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        usuarioID INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
                        gasolineraID INTEGER NOT NULL REFERENCES gasolineras(id) ON DELETE CASCADE,
                        llegadaEn INTEGER NOT NULL,
                        salidaEn INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX index_visitas_gasolinera_usuarioID_salidaEn ON visitas_gasolinera(usuarioID, salidaEn)")
                db.execSQL("CREATE INDEX index_visitas_gasolinera_gasolineraID ON visitas_gasolinera(gasolineraID)")
            }
        }

        internal val MIGRACION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehiculos ADD COLUMN litrosHabituales REAL")
                db.execSQL(
                    """
                    CREATE TABLE destinos_viaje (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        usuarioID INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
                        nombre TEXT NOT NULL,
                        direccion TEXT NOT NULL,
                        latitud REAL NOT NULL,
                        longitud REAL NOT NULL,
                        favorito INTEGER NOT NULL,
                        activo INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX index_destinos_viaje_usuarioID ON destinos_viaje(usuarioID)")
            }
        }

        internal val MIGRACION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehiculos ADD COLUMN combustible TEXT")
            }
        }

        private var instancia: GasoSmartDatabase? = null

        @Synchronized
        fun obtener(contexto: Context): GasoSmartDatabase {
            return instancia ?: Room.databaseBuilder(
                contexto.applicationContext,
                GasoSmartDatabase::class.java,
                "gazosmart.db"
            ).addMigrations(MIGRACION_1_2, MIGRACION_2_3, MIGRACION_3_4, MIGRACION_4_5, MIGRACION_5_6)
                .build().also { instancia = it }
        }
    }
}

package com.example.gazosmart.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.model.Vehiculo

@Database(
    entities = [
        Gasolinera::class,
        EvaluacionServicio::class,
        ReporteSaturacion::class,
        Vehiculo::class,
        PreferenciasUsuario::class
    ],
    version = 3,
    exportSchema = true
)
abstract class GasoSmartDatabase : RoomDatabase() {
    abstract fun gasolineras(): GasolineraDao
    abstract fun evaluaciones(): EvaluacionServicioDao
    abstract fun reportes(): ReporteSaturacionDao
    abstract fun vehiculos(): VehiculoDao
    abstract fun preferencias(): PreferenciasDao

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

        private var instancia: GasoSmartDatabase? = null

        @Synchronized
        fun obtener(contexto: Context): GasoSmartDatabase {
            return instancia ?: Room.databaseBuilder(
                contexto.applicationContext,
                GasoSmartDatabase::class.java,
                "gazosmart.db"
            ).addMigrations(MIGRACION_1_2, MIGRACION_2_3).build().also { instancia = it }
        }
    }
}

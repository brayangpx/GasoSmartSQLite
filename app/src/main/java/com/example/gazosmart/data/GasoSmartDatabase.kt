package com.example.gazosmart.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion

@Database(
    entities = [Gasolinera::class, EvaluacionServicio::class, ReporteSaturacion::class],
    version = 2,
    exportSchema = true
)
abstract class GasoSmartDatabase : RoomDatabase() {
    abstract fun gasolineras(): GasolineraDao
    abstract fun evaluaciones(): EvaluacionServicioDao
    abstract fun reportes(): ReporteSaturacionDao

    companion object {
        internal val MIGRACION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gasolineras ADD COLUMN entidadFederativa TEXT NOT NULL DEFAULT ''")
            }
        }

        private var instancia: GasoSmartDatabase? = null

        @Synchronized
        fun obtener(contexto: Context): GasoSmartDatabase {
            return instancia ?: Room.databaseBuilder(
                contexto.applicationContext,
                GasoSmartDatabase::class.java,
                "gazosmart.db"
            ).addMigrations(MIGRACION_1_2).build().also { instancia = it }
        }
    }
}

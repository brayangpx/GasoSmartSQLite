package com.example.gazosmart.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion

@Database(
    entities = [Gasolinera::class, EvaluacionServicio::class, ReporteSaturacion::class],
    version = 1,
    exportSchema = true
)
abstract class GasoSmartDatabase : RoomDatabase() {
    abstract fun gasolineras(): GasolineraDao
    abstract fun evaluaciones(): EvaluacionServicioDao
    abstract fun reportes(): ReporteSaturacionDao

    companion object {
        private var instancia: GasoSmartDatabase? = null

        @Synchronized
        fun obtener(contexto: Context): GasoSmartDatabase {
            return instancia ?: Room.databaseBuilder(
                contexto.applicationContext,
                GasoSmartDatabase::class.java,
                "gazosmart.db"
            ).build().also { instancia = it }
        }
    }
}

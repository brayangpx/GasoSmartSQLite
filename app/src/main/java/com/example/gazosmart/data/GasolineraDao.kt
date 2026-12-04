package com.example.gazosmart.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion

@Dao
interface GasolineraDao {
    @Query("SELECT * FROM gasolineras ORDER BY nombre COLLATE NOCASE, id")
    suspend fun listar(): List<Gasolinera>

    @Query("SELECT * FROM gasolineras WHERE permiso IS NOT NULL")
    suspend fun listarImportadas(): List<Gasolinera>

    @Query(
        "SELECT * FROM gasolineras WHERE permiso IS NOT NULL " +
            "AND (TRIM(municipio) = '' OR TRIM(entidadFederativa) = '')"
    )
    suspend fun listarUbicacionesPendientes(): List<Gasolinera>

    @Query("SELECT * FROM gasolineras WHERE id = :id")
    suspend fun buscar(id: Int): Gasolinera?

    @Insert
    suspend fun insertar(gasolinera: Gasolinera)

    @Update
    suspend fun actualizar(gasolinera: Gasolinera)

    @Upsert
    suspend fun guardarImportadas(gasolineras: List<Gasolinera>)

    @Query("DELETE FROM gasolineras WHERE id = :id AND permiso IS NULL")
    suspend fun eliminarManual(id: Int): Int
}

@Dao
interface EvaluacionServicioDao {
    @Query("SELECT * FROM evaluaciones_servicio ORDER BY id")
    suspend fun listar(): List<EvaluacionServicio>

    @Insert
    suspend fun insertar(evaluacion: EvaluacionServicio)
}

@Dao
interface ReporteSaturacionDao {
    @Query("SELECT * FROM reportes_saturacion ORDER BY id")
    suspend fun listar(): List<ReporteSaturacion>

    @Insert
    suspend fun insertar(reporte: ReporteSaturacion)
}

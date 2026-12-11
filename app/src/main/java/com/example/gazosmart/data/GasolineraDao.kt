package com.example.gazosmart.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.model.Vehiculo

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
    suspend fun actualizar(gasolinera: Gasolinera): Int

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

@Dao
interface VehiculoDao {
    @Query("SELECT * FROM vehiculos ORDER BY activo DESC, nombre COLLATE NOCASE, id")
    suspend fun listar(): List<Vehiculo>

    @Query("SELECT * FROM vehiculos WHERE id = :id")
    suspend fun buscar(id: Int): Vehiculo?

    @Insert
    suspend fun insertar(vehiculo: Vehiculo): Long

    @Update
    suspend fun actualizar(vehiculo: Vehiculo): Int

    @Query("DELETE FROM vehiculos WHERE id = :id")
    suspend fun eliminar(id: Int): Int

    @Query("UPDATE vehiculos SET activo = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun marcarActivo(id: Int)

    @Query("UPDATE vehiculos SET activo = 0")
    suspend fun desactivarTodos()
}

@Dao
interface PreferenciasDao {
    @Query("SELECT * FROM preferencias_usuario WHERE id = 1")
    suspend fun obtener(): PreferenciasUsuario?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(preferencias: PreferenciasUsuario)
}

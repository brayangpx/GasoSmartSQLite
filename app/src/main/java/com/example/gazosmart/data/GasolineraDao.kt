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
import com.example.gazosmart.model.Usuario
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.model.VisitaGasolinera
import kotlinx.coroutines.flow.Flow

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
    @Query("SELECT * FROM vehiculos WHERE usuarioID = :usuarioID ORDER BY activo DESC, nombre COLLATE NOCASE, id")
    suspend fun listar(usuarioID: Int): List<Vehiculo>

    @Query("SELECT * FROM vehiculos WHERE id = :id AND usuarioID = :usuarioID")
    suspend fun buscar(id: Int, usuarioID: Int): Vehiculo?

    @Insert
    suspend fun insertar(vehiculo: Vehiculo): Long

    @Update
    suspend fun actualizar(vehiculo: Vehiculo): Int

    @Query("DELETE FROM vehiculos WHERE id = :id AND usuarioID = :usuarioID")
    suspend fun eliminar(id: Int, usuarioID: Int): Int

    @Query("UPDATE vehiculos SET activo = (id = :id) WHERE usuarioID = :usuarioID")
    suspend fun marcarActivo(id: Int, usuarioID: Int)
}

@Dao
interface PreferenciasDao {
    @Query("SELECT * FROM preferencias_usuario WHERE usuarioID = :usuarioID")
    suspend fun obtener(usuarioID: Int): PreferenciasUsuario?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(preferencias: PreferenciasUsuario)
}

@Dao
interface UsuarioDao {
    @Query("SELECT * FROM usuarios ORDER BY activo DESC, alias COLLATE NOCASE, id")
    suspend fun listar(): List<Usuario>

    @Query("SELECT * FROM usuarios WHERE activo = 1 LIMIT 1")
    suspend fun buscarActivo(): Usuario?

    @Query("SELECT id FROM usuarios WHERE activo = 1 LIMIT 1")
    fun observarActivo(): Flow<Int?>

    @Insert
    suspend fun insertar(usuario: Usuario): Long

    @Query("UPDATE usuarios SET alias = :alias WHERE id = :id")
    suspend fun cambiarAlias(id: Int, alias: String)

    @Query("UPDATE usuarios SET activo = (id = :id)")
    suspend fun marcarActivo(id: Int)
}

@Dao
interface VisitaGasolineraDao {
    @Query("SELECT * FROM visitas_gasolinera WHERE usuarioID = :usuarioID ORDER BY llegadaEn DESC, id DESC")
    suspend fun listar(usuarioID: Int): List<VisitaGasolinera>

    @Query("SELECT * FROM visitas_gasolinera WHERE usuarioID = :usuarioID AND salidaEn IS NULL LIMIT 1")
    fun observarActiva(usuarioID: Int): Flow<VisitaGasolinera?>

    @Query("SELECT EXISTS(SELECT 1 FROM visitas_gasolinera WHERE usuarioID = :usuarioID AND salidaEn IS NULL)")
    suspend fun tieneActiva(usuarioID: Int): Boolean

    @Insert
    suspend fun insertar(visita: VisitaGasolinera)

    @Query(
        """
        UPDATE visitas_gasolinera SET salidaEn = MAX(:salidaEn, llegadaEn)
        WHERE id = :id AND usuarioID = :usuarioID AND salidaEn IS NULL
        """
    )
    suspend fun finalizar(id: Long, usuarioID: Int, salidaEn: Long): Int
}

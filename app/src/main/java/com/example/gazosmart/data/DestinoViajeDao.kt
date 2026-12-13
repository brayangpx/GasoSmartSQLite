package com.example.gazosmart.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.gazosmart.model.DestinoViaje

@Dao
interface DestinoViajeDao {
    @Query("SELECT * FROM destinos_viaje WHERE usuarioID = :usuarioID ORDER BY nombre COLLATE NOCASE, id")
    suspend fun listar(usuarioID: Int): List<DestinoViaje>

    @Query("SELECT * FROM destinos_viaje WHERE id = :id AND usuarioID = :usuarioID")
    suspend fun buscar(id: Int, usuarioID: Int): DestinoViaje?

    @Insert
    suspend fun insertar(destino: DestinoViaje): Long

    @Update
    suspend fun actualizar(destino: DestinoViaje)

    @Query("UPDATE destinos_viaje SET activo = 0 WHERE usuarioID = :usuarioID AND activo = 1")
    suspend fun desactivar(usuarioID: Int)

    @Query("UPDATE destinos_viaje SET activo = 1 WHERE id = :id AND usuarioID = :usuarioID AND favorito = 1")
    suspend fun activarFavorito(id: Int, usuarioID: Int): Int

    @Query("DELETE FROM destinos_viaje WHERE usuarioID = :usuarioID AND favorito = 0")
    suspend fun eliminarTemporales(usuarioID: Int)

    @Query("DELETE FROM destinos_viaje WHERE id = :id AND usuarioID = :usuarioID AND favorito = 1")
    suspend fun eliminarFavorito(id: Int, usuarioID: Int): Int
}

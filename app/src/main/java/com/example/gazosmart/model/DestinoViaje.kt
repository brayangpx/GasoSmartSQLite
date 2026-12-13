package com.example.gazosmart.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "destinos_viaje",
    foreignKeys = [ForeignKey(
        entity = Usuario::class,
        parentColumns = ["id"],
        childColumns = ["usuarioID"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("usuarioID")]
)
data class DestinoViaje(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val usuarioID: Int,
    val nombre: String,
    val direccion: String,
    val latitud: Double,
    val longitud: Double,
    val favorito: Boolean,
    val activo: Boolean = false
)

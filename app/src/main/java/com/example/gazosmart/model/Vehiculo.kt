package com.example.gazosmart.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vehiculos",
    foreignKeys = [ForeignKey(
        entity = Usuario::class,
        parentColumns = ["id"],
        childColumns = ["usuarioID"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("usuarioID")]
)
data class Vehiculo(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nombre: String,
    val tipo: String,
    val rendimientoKmPorLitro: Double,
    val activo: Boolean = false,
    val usuarioID: Int = 1,
    val litrosHabituales: Double? = null,
    val combustible: String? = null
)

package com.example.gazosmart.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "preferencias_usuario",
    foreignKeys = [ForeignKey(
        entity = Usuario::class,
        parentColumns = ["id"],
        childColumns = ["usuarioID"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class PreferenciasUsuario(
    @PrimaryKey val usuarioID: Int = 1,
    val combustibleHabitual: String = "Regular",
    val prioridadBusqueda: String = "Menor precio",
    val radioBusquedaKm: Double = 10.0,
    val vozAutomatica: Boolean = true
)

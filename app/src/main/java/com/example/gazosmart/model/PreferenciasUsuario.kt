package com.example.gazosmart.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "preferencias_usuario")
data class PreferenciasUsuario(
    @PrimaryKey val id: Int = 1,
    val combustibleHabitual: String = "Regular",
    val prioridadBusqueda: String = "Menor precio",
    val radioBusquedaKm: Double = 10.0,
    val vozAutomatica: Boolean = true
)

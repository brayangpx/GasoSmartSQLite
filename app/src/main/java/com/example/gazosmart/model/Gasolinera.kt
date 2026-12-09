package com.example.gazosmart.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "gasolineras", indices = [Index(value = ["permiso"], unique = true)])
data class Gasolinera(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nombre: String,
    val marca: String = "",
    val direccion: String = "",
    val municipio: String = "",
    val precioRegular: Double? = null,
    val precioPremium: Double? = null,
    val precioDiesel: Double? = null,
    val distanciaDesvioIdaKm: Double? = null,
    val activa: Boolean = true,
    val permiso: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val fechaConsulta: Long? = null,
    val preciosPorConfirmar: String = "",
    @ColumnInfo(defaultValue = "''") val entidadFederativa: String = "",
    val fotoUri: String? = null
) {
    val esDeApi: Boolean
        get() = permiso != null
}

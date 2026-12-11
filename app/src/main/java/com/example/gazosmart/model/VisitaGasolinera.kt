package com.example.gazosmart.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "visitas_gasolinera",
    foreignKeys = [
        ForeignKey(
            entity = Usuario::class,
            parentColumns = ["id"],
            childColumns = ["usuarioID"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Gasolinera::class,
            parentColumns = ["id"],
            childColumns = ["gasolineraID"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("usuarioID", "salidaEn"), Index("gasolineraID")]
)
data class VisitaGasolinera(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val usuarioID: Int,
    val gasolineraID: Int,
    val llegadaEn: Long,
    val salidaEn: Long? = null
) {
    fun duracionMs(ahora: Long): Long = ((salidaEn ?: ahora) - llegadaEn).coerceAtLeast(0)
}

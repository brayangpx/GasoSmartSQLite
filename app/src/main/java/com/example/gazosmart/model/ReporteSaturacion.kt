package com.example.gazosmart.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reportes_saturacion",
    foreignKeys = [ForeignKey(
        entity = Gasolinera::class,
        parentColumns = ["id"],
        childColumns = ["gasolineraID"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("gasolineraID")]
)
data class ReporteSaturacion(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val gasolineraID: Int,
    val vehiculosEnEspera: Int,
    val esperaMinutos: Int,
    val fechaHora: String
)

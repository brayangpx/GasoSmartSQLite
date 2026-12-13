package com.example.gazosmart.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "evaluaciones_servicio",
    foreignKeys = [ForeignKey(
        entity = Gasolinera::class,
        parentColumns = ["id"],
        childColumns = ["gasolineraID"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("gasolineraID")]
)
data class EvaluacionServicio(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val gasolineraID: Int,
    val atencion: Int,
    val limpieza: Int,
    val rapidez: Int,
    val comentario: String = "",
    val fecha: String
)

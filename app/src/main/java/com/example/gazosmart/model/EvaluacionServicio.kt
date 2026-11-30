package com.example.gazosmart.model

data class EvaluacionServicio(
    val id: Int,
    val gasolineraID: Int,
    var atencion: Int,
    var limpieza: Int,
    var rapidez: Int,
    var comentario: String="",
    var fecha: String
)

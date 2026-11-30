package com.example.gazosmart.model



data class ReporteSaturacion(
    val id: Int,
    val gasolineraID: Int,
    var vehiculosEnEspera: Int,
    var esperaMinutos: Int,
    var fechaHora: String
)

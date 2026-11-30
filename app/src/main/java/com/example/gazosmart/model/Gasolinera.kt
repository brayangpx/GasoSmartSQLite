package com.example.gazosmart.model

data class Gasolinera(
    val id: Int,
    var nombre: String,
    var marca: String,
    var direccion: String,
    var municipio: String,
    var precioRegular: Double?,
    var precioPremium: Double?,
    var precioDiesel: Double?,
    var distanciaDesvioIdaKm: Double,
    var activa: Boolean
)
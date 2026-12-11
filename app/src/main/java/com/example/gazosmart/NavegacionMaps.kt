package com.example.gazosmart

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.gazosmart.model.Gasolinera

fun abrirRutaGoogleMaps(contexto: Context, gasolinera: Gasolinera): Boolean {
    val lat = gasolinera.latitud
    val lon = gasolinera.longitud
    val destinoNavegacion: String
    val destinoWeb: String

    if (lat != null && lon != null) {
        destinoNavegacion = "$lat,$lon"
        destinoWeb = "$lat,$lon"
    } else {
        val textoDireccion = listOf(
            gasolinera.nombre,
            gasolinera.direccion,
            gasolinera.municipio,
            gasolinera.entidadFederativa
        ).filter { it.isNotBlank() }.joinToString(", ")
        if (textoDireccion.isBlank()) {
            Toast.makeText(contexto, "Esta estación no tiene ubicación registrada", Toast.LENGTH_SHORT).show()
            return false
        }
        val codificado = Uri.encode(textoDireccion)
        destinoNavegacion = codificado
        destinoWeb = codificado
    }

    // 1. Intentar navegación directa en la app oficial de Google Maps
    val intentGoogleMaps = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("google.navigation:q=$destinoNavegacion&mode=d")
    ).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    try {
        contexto.startActivity(intentGoogleMaps)
        return true
    } catch (_: ActivityNotFoundException) {
        // 2. Respaldo universal (abre Google Maps en navegador u otra app de mapas instalada)
        val urlRespaldo = Uri.parse(
            "https://www.google.com/maps/dir/?api=1&destination=$destinoWeb&travelmode=driving&dir_action=navigate"
        )
        val intentWeb = Intent(Intent.ACTION_VIEW, urlRespaldo).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            contexto.startActivity(intentWeb)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                contexto,
                "No se encontró Google Maps ni un navegador para abrir la ruta",
                Toast.LENGTH_LONG
            ).show()
            false
        }
    }
}

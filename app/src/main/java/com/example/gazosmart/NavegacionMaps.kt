package com.example.gazosmart

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.Gasolinera

fun abrirRutaGoogleMaps(
    contexto: Context,
    gasolinera: Gasolinera,
    usuarioID: Int,
    destinoViaje: DestinoViaje? = null
): Boolean {
    val lat = gasolinera.latitud
    val lon = gasolinera.longitud
    val tieneCoordenadas = lat != null && lon != null && validarCoordenadas(lat, lon)
    val destino: String

    if (tieneCoordenadas) {
        destino = "$lat,$lon"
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
        destino = Uri.encode(textoDireccion)
    }

    val rutaConParada = destinoViaje?.let {
        Uri.parse("https://www.google.com/maps/dir/").buildUpon()
            .appendQueryParameter("api", "1")
            .appendQueryParameter("destination", "${it.latitud},${it.longitud}")
            .appendQueryParameter("waypoints", Uri.decode(destino))
            .appendQueryParameter("travelmode", "driving")
            .appendQueryParameter("dir_action", "navigate")
            .build()
    }

    val intentGoogleMaps = Intent(
        Intent.ACTION_VIEW,
        rutaConParada ?: Uri.parse("google.navigation:q=$destino&mode=d")
    ).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    val deteccionIniciada = tieneCoordenadas &&
        ServicioVisitaAutomatica.iniciar(contexto, usuarioID, gasolinera.id)
    val cronometroIniciado = ServicioCronometroMaps.abrir(contexto, usuarioID, gasolinera)
    try {
        contexto.startActivity(intentGoogleMaps)
        return true
    } catch (_: ActivityNotFoundException) {
        val urlRespaldo = rutaConParada ?: Uri.parse(
            "https://www.google.com/maps/dir/?api=1&destination=$destino&travelmode=driving&dir_action=navigate"
        )
        val intentWeb = Intent(Intent.ACTION_VIEW, urlRespaldo).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            contexto.startActivity(intentWeb)
            true
        } catch (_: ActivityNotFoundException) {
            if (deteccionIniciada) ServicioVisitaAutomatica.cancelarRuta(contexto, usuarioID, gasolinera.id)
            if (cronometroIniciado) ServicioCronometroMaps.cerrar(contexto)
            Toast.makeText(
                contexto,
                "No se encontró Google Maps ni un navegador para abrir la ruta",
                Toast.LENGTH_LONG
            ).show()
            false
        }
    }
}

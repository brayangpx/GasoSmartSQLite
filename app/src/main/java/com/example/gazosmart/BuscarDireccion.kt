package com.example.gazosmart

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class DireccionEncontrada(val etiqueta: String, val punto: PuntoRuta)

internal suspend fun buscarDirecciones(contexto: Context, consulta: String): List<DireccionEncontrada> {
    val geocoder = obtenerGeocoder(contexto)
    val resultados = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        consultarGeocoder(8_000) { receptor -> geocoder.getFromLocationName(consulta, 5, receptor) }
    } else {
        withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            geocoder.getFromLocationName(consulta, 5).orEmpty()
        }
    }

    return resultados.mapNotNull { direccion ->
        val etiqueta = direccion.getAddressLine(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        if (!direccion.hasLatitude() || !direccion.hasLongitude() ||
            !validarCoordenadas(direccion.latitude, direccion.longitude)) return@mapNotNull null
        DireccionEncontrada(etiqueta, PuntoRuta(direccion.latitude, direccion.longitude))
    }.distinct()
}

internal suspend fun buscarDireccionDelPunto(contexto: Context, punto: PuntoRuta): String? {
    val geocoder = obtenerGeocoder(contexto)
    val resultados = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        consultarGeocoder(3_000) { receptor -> geocoder.getFromLocation(punto.latitud, punto.longitud, 1, receptor) }
    } else {
        withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(punto.latitud, punto.longitud, 1).orEmpty()
        }
    }
    return resultados.firstOrNull()?.getAddressLine(0)?.takeIf { it.isNotBlank() }
}

private fun obtenerGeocoder(contexto: Context): Geocoder {
    if (!Geocoder.isPresent()) throw IOException("La búsqueda de direcciones no está disponible en este dispositivo")
    return Geocoder(contexto, Locale.forLanguageTag("es-MX"))
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private suspend fun consultarGeocoder(
    limiteMs: Long,
    buscar: (Geocoder.GeocodeListener) -> Unit
): List<Address> = withTimeoutOrNull(limiteMs) {
    suspendCancellableCoroutine { espera ->
        buscar(object : Geocoder.GeocodeListener {
            override fun onGeocode(addresses: MutableList<Address>) {
                if (espera.isActive) espera.resume(addresses)
            }

            override fun onError(errorMessage: String?) {
                if (espera.isActive) espera.resumeWithException(IOException(errorMessage))
            }
        })
    }
} ?: throw IOException("La búsqueda de direcciones tardó demasiado")

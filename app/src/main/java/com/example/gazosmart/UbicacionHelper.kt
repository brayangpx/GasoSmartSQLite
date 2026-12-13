package com.example.gazosmart

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class CoordenadaUsuario(
    val latitud: Double,
    val longitud: Double,
    val marcaTiempo: Long = System.currentTimeMillis()
)

fun tienePermisoUbicacion(contexto: Context): Boolean {
    val aproximado = ContextCompat.checkSelfPermission(
        contexto,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    return tieneUbicacionPrecisa(contexto) || aproximado
}

internal fun tieneUbicacionPrecisa(contexto: Context): Boolean =
    ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
suspend fun obtenerUbicacionActual(
    contexto: Context,
    tiempoEsperaMs: Long = 4500L,
    maxAntiguedadCacheMs: Long = 90_000L
): CoordenadaUsuario? {
    if (!tienePermisoUbicacion(contexto)) return null
    val manager = contexto.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return null

    val proveedores = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )

    var mejorConocida: Location? = null
    for (proveedor in proveedores) {
        val conocida = runCatching { manager.getLastKnownLocation(proveedor) }.getOrNull() ?: continue
        if (mejorConocida == null || conocida.time > mejorConocida.time) {
            mejorConocida = conocida
        }
    }

    if (mejorConocida != null && System.currentTimeMillis() - mejorConocida.time in 0..maxAntiguedadCacheMs) {
        return CoordenadaUsuario(mejorConocida.latitude, mejorConocida.longitude, mejorConocida.time)
    }

    val proveedorActivo = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }

    if (proveedorActivo != null) {
        val fresca = withTimeoutOrNull(tiempoEsperaMs) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                runCatching {
                    LocationManagerCompat.getCurrentLocation(
                        manager,
                        proveedorActivo,
                        signal,
                        ContextCompat.getMainExecutor(contexto)
                    ) { ubicacion ->
                        if (cont.isActive) cont.resume(ubicacion)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        if (fresca != null) {
            return CoordenadaUsuario(fresca.latitude, fresca.longitude, fresca.time)
        }
    }

    return mejorConocida?.let { CoordenadaUsuario(it.latitude, it.longitude, it.time) }
}

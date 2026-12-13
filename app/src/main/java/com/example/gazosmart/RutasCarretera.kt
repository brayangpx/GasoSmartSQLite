package com.example.gazosmart

import com.example.gazosmart.model.DestinoViaje
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class PuntoRuta(val latitud: Double, val longitud: Double)

internal fun DestinoViaje.puntoRuta() = PuntoRuta(latitud, longitud)

internal data class DistanciasPorCarretera(
    val directaKm: Double?,
    val hastaEstacionKm: List<Double?>,
    val estacionADestinoKm: List<Double?>?
) {
    fun kilometrosImputables(indice: Int): Double? {
        val ida = hastaEstacionKm[indice] ?: return null
        val tramosRestantes = estacionADestinoKm ?: return ida
        val salida = tramosRestantes[indice] ?: return null
        val rutaDirecta = directaKm ?: return null
        return (ida + salida - rutaDirecta).coerceAtLeast(0.0)
    }
}

internal class RutasCarretera(private val clave: String = BuildConfig.ORS_API_KEY) {
    val configurado: Boolean get() = clave.isNotBlank()

    suspend fun consultar(
        origen: PuntoRuta,
        estaciones: List<PuntoRuta>,
        destino: PuntoRuta?
    ): DistanciasPorCarretera = coroutineScope {
        val hastaEstacion = mutableListOf<Double?>()
        val estacionADestino = destino?.let { mutableListOf<Double?>() }
        var directa: Double? = null

        for ((numero, grupo) in estaciones.chunked(200).withIndex()) {
            val consultarDirecta = destino != null && numero == 0
            val destinoDirecto = if (consultarDirecta) listOfNotNull(destino) else emptyList()
            val origenes = listOf(0)
            val destinos = (1..(grupo.size + destinoDirecto.size)).toList()
            val ida = async { matriz(listOf(origen) + grupo + destinoDirecto, origenes, destinos).single() }
            val salida = destino?.let {
                async { matriz(grupo + it, grupo.indices.toList(), listOf(grupo.size)).map { fila -> fila.single() } }
            }
            val distancias = ida.await()
            hastaEstacion.addAll(distancias.take(grupo.size))
            if (consultarDirecta) {
                directa = distancias.last() ?: throw IOException("No hay ruta por carretera al destino")
            }
            if (salida != null) estacionADestino?.addAll(salida.await())
        }
        DistanciasPorCarretera(directa, hastaEstacion, estacionADestino)
    }

    private suspend fun matriz(
        puntos: List<PuntoRuta>,
        origenes: List<Int>,
        destinos: List<Int>
    ): List<List<Double?>> = withContext(Dispatchers.IO) {
        val cuerpo = JSONObject()
            .put("locations", JSONArray(puntos.map { JSONArray(listOf(it.longitud, it.latitud)) }))
            .put("sources", JSONArray(origenes.map(Int::toString)))
            .put("destinations", JSONArray(destinos.map(Int::toString)))
            .put("metrics", JSONArray(listOf("distance")))
            .put("units", "km")
        val conexion = URL("https://api.heigit.org/openrouteservice/v2/matrix/driving-car")
            .openConnection() as HttpURLConnection
        try {
            conexion.requestMethod = "POST"
            conexion.connectTimeout = 6_000
            conexion.readTimeout = 10_000
            conexion.instanceFollowRedirects = false
            conexion.setRequestProperty("Authorization", clave)
            conexion.setRequestProperty("Content-Type", "application/json")
            conexion.doOutput = true
            conexion.outputStream.use { it.write(cuerpo.toString().toByteArray(Charsets.UTF_8)) }
            if (conexion.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Servicio de rutas: HTTP ${conexion.responseCode}")
            }
            val respuesta = conexion.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val distancias = JSONObject(respuesta).getJSONArray("distances")
            require(distancias.length() == origenes.size)
            List(origenes.size) { fila ->
                val valores = distancias.getJSONArray(fila)
                require(valores.length() == destinos.size)
                List(destinos.size) { columna ->
                    valores.optDouble(columna).takeIf { it.isFinite() && it >= 0.0 }
                }
            }
        } finally {
            conexion.disconnect()
        }
    }
}

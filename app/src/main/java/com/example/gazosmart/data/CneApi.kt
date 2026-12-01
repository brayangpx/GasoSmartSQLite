package com.example.gazosmart.data

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class EstacionCne(
    val permiso: String,
    val nombre: String,
    val latitud: Double?,
    val longitud: Double?
)

internal enum class CombustibleCne(val clave: String, val etiqueta: String) {
    REGULAR("regular", "Regular"),
    PREMIUM("premium", "Premium"),
    DIESEL("diesel", "Diésel")
}

internal data class PreciosEstacionCne(
    val estacion: EstacionCne,
    val precios: Map<CombustibleCne, Set<Double>>
)

internal class CneApi {
    suspend fun descargar(): List<PreciosEstacionCne> = withContext(Dispatchers.IO) {
        val estaciones = descargarXml("places", ::leerEstaciones)
        val precios = descargarXml("prices", ::leerPrecios)
        val porPermiso = vincularPorPermiso(estaciones, precios)
        if (porPermiso.isEmpty()) throw IOException("La CNE no devolvió estaciones con precios")
        porPermiso
    }

    private fun <T> descargarXml(ruta: String, leer: (XmlPullParser) -> T): T {
        val url = URL("https://publicacionexterna.azurewebsites.net/publicaciones/$ruta")
        val conexion = url.openConnection() as HttpURLConnection
        conexion.connectTimeout = 15_000
        conexion.readTimeout = 25_000
        conexion.useCaches = false
        try {
            if (conexion.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Respuesta de la CNE: HTTP ${conexion.responseCode}")
            }
            return conexion.inputStream.buffered().use { entrada ->
                val parser = Xml.newPullParser()
                parser.setInput(entrada, null)
                val resultado = leer(parser)
                if (parser.next() != XmlPullParser.END_DOCUMENT) {
                    throw IOException("Contenido adicional en el XML de la CNE")
                }
                resultado
            }
        } finally {
            conexion.disconnect()
        }
    }
}

internal fun leerEstaciones(parser: XmlPullParser): Map<String, EstacionCne> {
    val estaciones = mutableMapOf<String, EstacionCne>()
    parser.nextTag()
    parser.require(XmlPullParser.START_TAG, null, "places")
    parser.leerHijos { etiqueta ->
        if (etiqueta != "place") {
            omitirElemento()
            return@leerHijos
        }
        val id = getAttributeValue(null, "place_id").orEmpty()
        var permiso = ""
        var nombre = ""
        var latitud: Double? = null
        var longitud: Double? = null
        leerHijos { campo ->
            when (campo) {
                "cre_id" -> permiso = nextText().trim().uppercase()
                "name" -> nombre = nextText().trim()
                "location" -> leerHijos { eje ->
                    when (eje) {
                        "x" -> longitud = nextText().trim().toDoubleOrNull()
                            ?.takeIf { it in -180.0..180.0 }
                        "y" -> latitud = nextText().trim().toDoubleOrNull()
                            ?.takeIf { it in -90.0..90.0 }
                        else -> omitirElemento()
                    }
                }
                else -> omitirElemento()
            }
        }
        if (id.isNotBlank() && permiso.isNotBlank() && nombre.isNotBlank()) {
            estaciones[id] = EstacionCne(permiso, nombre, latitud, longitud)
        }
    }
    return estaciones
}

internal fun leerPrecios(parser: XmlPullParser): Map<String, Map<CombustibleCne, Set<Double>>> {
    val precios = mutableMapOf<String, MutableMap<CombustibleCne, MutableSet<Double>>>()
    val combustibles = CombustibleCne.entries.associateBy { it.clave }
    parser.nextTag()
    parser.require(XmlPullParser.START_TAG, null, "places")
    parser.leerHijos { etiqueta ->
        if (etiqueta != "place") {
            omitirElemento()
            return@leerHijos
        }
        val id = getAttributeValue(null, "place_id").orEmpty()
        leerHijos preciosDeEstacion@{ campo ->
            if (campo != "gas_price") {
                omitirElemento()
                return@preciosDeEstacion
            }
            val combustible = combustibles[getAttributeValue(null, "type")]
            val precio = nextText().trim().toDoubleOrNull()
            if (id.isNotBlank() && combustible != null && precio != null &&
                precio.isFinite() && precio > 0
            ) {
                precios.getOrPut(id) { mutableMapOf() }
                    .getOrPut(combustible) { mutableSetOf() }
                    .add(precio)
            }
        }
    }
    return precios
}

internal fun vincularPorPermiso(
    estaciones: Map<String, EstacionCne>,
    precios: Map<String, Map<CombustibleCne, Set<Double>>>
): List<PreciosEstacionCne> {
    val datos = mutableMapOf<String, EstacionCne>()
    val porPermiso = mutableMapOf<String, MutableMap<CombustibleCne, MutableSet<Double>>>()
    for ((id, combustibles) in precios) {
        val estacion = estaciones[id] ?: continue
        datos.putIfAbsent(estacion.permiso, estacion)
        val agrupados = porPermiso.getOrPut(estacion.permiso) { mutableMapOf() }
        for ((combustible, valores) in combustibles) {
            agrupados.getOrPut(combustible) { mutableSetOf() }.addAll(valores)
        }
    }
    return porPermiso.map { (permiso, combustibles) ->
        PreciosEstacionCne(datos.getValue(permiso), combustibles)
    }
}

private inline fun XmlPullParser.leerHijos(leer: XmlPullParser.(String) -> Unit) {
    while (nextTag() == XmlPullParser.START_TAG) {
        leer(name)
    }
}

private fun XmlPullParser.omitirElemento() {
    val nivelInicial = depth
    do {
        if (next() == XmlPullParser.END_DOCUMENT) throw IOException("XML incompleto")
    } while (eventType != XmlPullParser.END_TAG || depth != nivelInicial)
}

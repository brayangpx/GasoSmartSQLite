package com.example.gazosmart

import android.content.Context
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.Gasolinera
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToLong

internal const val MENOR_COSTO_TOTAL = "Menor costo total"

internal data class CandidataCosto(val gasolinera: Gasolinera, val punto: PuntoRuta, val precio: Double)

internal fun candidatasCosto(
    lista: List<Gasolinera>,
    origen: PuntoRuta,
    combustible: String,
    radioBusquedaKm: Double
): List<CandidataCosto> = lista.mapNotNull { gasolinera ->
    if (!gasolinera.activa) return@mapNotNull null
    val latitud = gasolinera.latitud ?: return@mapNotNull null
    val longitud = gasolinera.longitud ?: return@mapNotNull null
    if (!validarCoordenadas(latitud, longitud)) return@mapNotNull null
    val distancia = distanciaKm(origen.latitud, origen.longitud, latitud, longitud)
    if (distancia > radioBusquedaKm) return@mapNotNull null
    val precio = precioCombustible(gasolinera, combustible)
        ?.takeIf { it.isFinite() && it > 0 } ?: return@mapNotNull null
    CandidataCosto(gasolinera, PuntoRuta(latitud, longitud), precio)
}

internal data class CostoEstacionCarretera(
    val gasolinera: Gasolinera,
    val cargaMxn: Double,
    val trasladoMxn: Double,
    val kilometros: Double
) {
    val totalMxn: Double get() = cargaMxn + trasladoMxn
}

internal data class ComparacionCostosCarretera(
    val estaciones: List<CostoEstacionCarretera>,
    val referencia: CostoEstacionCarretera
) {
    val recomendada: CostoEstacionCarretera get() = estaciones.first()
    val ahorroMxn: Double get() = (referencia.totalMxn - recomendada.totalMxn).coerceAtLeast(0.0)
}

internal fun compararCostosConDistancias(
    candidatas: List<CandidataCosto>,
    distancias: DistanciasPorCarretera,
    litros: Double,
    rendimiento: Double
): ComparacionCostosCarretera? {
    if (!validarLitrosHabituales(litros)) return null
    data class Opcion(val candidata: CandidataCosto, val kilometros: Double)

    val opciones = candidatas.mapIndexedNotNull { indice, candidata ->
        distancias.kilometrosImputables(indice)?.let { Opcion(candidata, it) }
    }
    val referencia = opciones.minWithOrNull(
        compareBy<Opcion> { it.kilometros }.thenBy { it.candidata.precio }
    ) ?: return null

    val comparadas = opciones.mapNotNull { opcion ->
        val traslado = estimarTraslado(opcion.kilometros, rendimiento, referencia.candidata.precio)
            ?.costoEstimadoMxn ?: return@mapNotNull null
        val costo = CostoEstacionCarretera(
            gasolinera = opcion.candidata.gasolinera,
            cargaMxn = costoCarga(litros, opcion.candidata.precio),
            trasladoMxn = traslado,
            kilometros = opcion.kilometros
        )
        costo.takeIf { it.totalMxn.isFinite() }
    }
    val costoReferencia = comparadas.firstOrNull { it.gasolinera.id == referencia.candidata.gasolinera.id }
        ?: return null
    return ComparacionCostosCarretera(
        estaciones = comparadas.sortedWith(
            compareBy<CostoEstacionCarretera> { (it.totalMxn * 100).roundToLong() }
                .thenBy { it.kilometros }
        ),
        referencia = costoReferencia
    )
}

internal class ErrorCostoPorCarretera(mensaje: String, val sinEstacionesEnRadio: Boolean = false) : Exception(mensaje)

internal suspend fun consultarCostosPorCarretera(
    contexto: Context,
    lista: List<Gasolinera>,
    combustible: String,
    radioBusquedaKm: Double,
    litros: Double,
    rendimiento: Double,
    ubicacionPrevia: CoordenadaUsuario?,
    destinoActivo: DestinoViaje?,
    onUbicacionActualizada: (CoordenadaUsuario) -> Unit
): ComparacionCostosCarretera {
    val rutas = RutasCarretera()
    if (!rutas.configurado) {
        throw ErrorCostoPorCarretera("El servicio de rutas aún no está configurado en esta versión.")
    }
    val vigenciaUbicacionMs = 30_000L
    fun reciente(coordenada: CoordenadaUsuario): Boolean =
        System.currentTimeMillis() - coordenada.marcaTiempo in 0..vigenciaUbicacionMs

    val ubicacion = ubicacionPrevia?.takeIf(::reciente)
        ?: obtenerUbicacionActual(contexto, maxAntiguedadCacheMs = vigenciaUbicacionMs)
            ?.takeIf(::reciente)?.also(onUbicacionActualizada)
        ?: throw ErrorCostoPorCarretera("No se pudo obtener tu ubicación GPS. Activa la ubicación del teléfono e inténtalo de nuevo.")
    val origen = PuntoRuta(ubicacion.latitud, ubicacion.longitud)
    val candidatas = candidatasCosto(lista, origen, combustible, radioBusquedaKm)
    if (candidatas.isEmpty()) {
        throw ErrorCostoPorCarretera(
            "No hay estaciones con ubicación y precio de $combustible en tu radio de búsqueda. " +
                "Revisa el catálogo o ajusta el radio en Perfiles y vehículos.",
            sinEstacionesEnRadio = true
        )
    }
    val distancias = try {
        withTimeoutOrNull(25_000L) {
            rutas.consultar(origen, candidatas.map { it.punto }, destinoActivo?.puntoRuta())
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
    if (distancias == null) {
        throw ErrorCostoPorCarretera("No se pudo consultar el recorrido por carretera. Revisa tu conexión e inténtalo de nuevo.")
    }
    return compararCostosConDistancias(candidatas, distancias, litros, rendimiento)
        ?: throw ErrorCostoPorCarretera("No se encontró una ruta por carretera para comparar las estaciones cercanas.")
}

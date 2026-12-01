package com.example.gazosmart.data

import androidx.room.withTransaction
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.validarEvaluacion
import com.example.gazosmart.validarGasolinera
import com.example.gazosmart.validarReporte
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val PRECIO_MINIMO_CNE_MXN_POR_LITRO = 1.0

data class DatosGasolineras(
    val gasolineras: List<Gasolinera>,
    val evaluaciones: List<EvaluacionServicio>,
    val reportes: List<ReporteSaturacion>
)

data class ResultadoActualizacion(val estaciones: Int, val estacionesConPreciosPorConfirmar: Int)

class GasolineraRepository internal constructor(
    private val db: GasoSmartDatabase,
    private val descargar: suspend () -> List<PreciosEstacionCne>
) {
    constructor(db: GasoSmartDatabase) : this(db, CneApi()::descargar)

    private val gasolineras = db.gasolineras()
    private val evaluaciones = db.evaluaciones()
    private val reportes = db.reportes()

    fun observarDatos(): Flow<DatosGasolineras> =
        db.invalidationTracker.createFlow("gasolineras", "evaluaciones_servicio", "reportes_saturacion")
            .map {
                db.withTransaction {
                    DatosGasolineras(gasolineras.listar(), evaluaciones.listar(), reportes.listar())
                }
            }

    suspend fun guardarGasolinera(gasolinera: Gasolinera) {
        require(validarGasolinera(gasolinera)) { "Verifica los datos de la gasolinera" }
        db.withTransaction {
            if (gasolinera.id == 0) {
                gasolineras.insertar(gasolinera)
            } else {
                val actual = checkNotNull(gasolineras.buscar(gasolinera.id))
                val editada = if (actual.permiso == null) gasolinera else actual.copy(
                    marca = gasolinera.marca,
                    direccion = gasolinera.direccion,
                    municipio = gasolinera.municipio,
                    distanciaDesvioIdaKm = gasolinera.distanciaDesvioIdaKm,
                    activa = gasolinera.activa
                )
                gasolineras.actualizar(editada)
            }
        }
    }

    suspend fun eliminarGasolinera(id: Int) {
        check(gasolineras.eliminarManual(id) == 1)
    }

    suspend fun guardarEvaluacion(evaluacion: EvaluacionServicio) {
        require(validarEvaluacion(evaluacion)) { "Ingresa calificaciones del 1 al 5 y una fecha válida" }
        evaluaciones.insertar(evaluacion)
    }

    suspend fun guardarReporte(reporte: ReporteSaturacion) {
        require(validarReporte(reporte)) { "Ingresa valores mayores o iguales a cero" }
        reportes.insertar(reporte)
    }

    suspend fun actualizarPrecios(): ResultadoActualizacion {
        val descarga = descargar()
        check(descarga.isNotEmpty())
        val fechaConsulta = System.currentTimeMillis()
        return db.withTransaction {
            val existentes = gasolineras.listarImportadas().associateBy { it.permiso }
            val actualizadas = descarga.map { datos ->
                val estacion = datos.estacion
                val actual = existentes[estacion.permiso] ?: Gasolinera(
                    nombre = estacion.nombre,
                    permiso = estacion.permiso
                )

                val preciosPorConfirmar = datos.precios.filterValues { valores ->
                    valores.size > 1 ||
                        valores.any { it < PRECIO_MINIMO_CNE_MXN_POR_LITRO }
                }.keys

                fun resolverPrecio(combustible: CombustibleCne, anterior: Double?): Double? {
                    return if (combustible in preciosPorConfirmar) anterior
                    else datos.precios[combustible]?.singleOrNull()
                }

                actual.copy(
                    nombre = estacion.nombre,
                    latitud = estacion.latitud,
                    longitud = estacion.longitud,
                    precioRegular = resolverPrecio(CombustibleCne.REGULAR, actual.precioRegular),
                    precioPremium = resolverPrecio(CombustibleCne.PREMIUM, actual.precioPremium),
                    precioDiesel = resolverPrecio(CombustibleCne.DIESEL, actual.precioDiesel),
                    fechaConsulta = fechaConsulta,
                    preciosPorConfirmar = preciosPorConfirmar.joinToString { it.etiqueta }
                )
            }
            gasolineras.guardarImportadas(actualizadas)
            ResultadoActualizacion(
                actualizadas.size,
                actualizadas.count { it.preciosPorConfirmar.isNotEmpty() }
            )
        }
    }
}

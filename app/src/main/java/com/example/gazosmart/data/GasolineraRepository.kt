package com.example.gazosmart.data

import android.content.Context
import androidx.room.withTransaction
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.normalizarBusqueda
import com.example.gazosmart.validarEvaluacion
import com.example.gazosmart.validarGasolinera
import com.example.gazosmart.validarPreferencias
import com.example.gazosmart.validarReporte
import com.example.gazosmart.validarVehiculo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val PRECIO_MINIMO_CNE_MXN_POR_LITRO = 1.0

data class DatosGasolineras(
    val gasolineras: List<Gasolinera>,
    val evaluaciones: List<EvaluacionServicio>,
    val reportes: List<ReporteSaturacion>,
    val vehiculos: List<Vehiculo> = emptyList(),
    val preferencias: PreferenciasUsuario = PreferenciasUsuario()
) {
    val vehiculoActivo: Vehiculo?
        get() = vehiculos.firstOrNull { it.activo }
}

data class ResultadoActualizacion(val estaciones: Int, val estacionesConPreciosPorConfirmar: Int)

class GasolineraRepository internal constructor(
    private val db: GasoSmartDatabase,
    private val cargarMunicipios: suspend () -> Map<String, MunicipioEstacion> = { emptyMap() },
    private val descargar: suspend () -> List<PreciosEstacionCne>
) {
    constructor(db: GasoSmartDatabase, contexto: Context) : this(
        db,
        CatalogoMunicipios(contexto.applicationContext)::cargar,
        CneApi()::descargar
    )

    private val gasolineras = db.gasolineras()
    private val evaluaciones = db.evaluaciones()
    private val reportes = db.reportes()
    private val vehiculos = db.vehiculos()
    private val preferencias = db.preferencias()

    fun observarDatos(): Flow<DatosGasolineras> =
        db.invalidationTracker.createFlow(
            "gasolineras",
            "evaluaciones_servicio",
            "reportes_saturacion",
            "vehiculos",
            "preferencias_usuario"
        ).map {
            db.withTransaction {
                DatosGasolineras(
                    gasolineras = gasolineras.listar(),
                    evaluaciones = evaluaciones.listar(),
                    reportes = reportes.listar(),
                    vehiculos = vehiculos.listar(),
                    preferencias = preferencias.obtener() ?: PreferenciasUsuario()
                )
            }
        }

    suspend fun completarMunicipiosGuardados() {
        db.withTransaction {
            val pendientes = gasolineras.listarUbicacionesPendientes()
            if (pendientes.isEmpty()) return@withTransaction

            val porPermiso = cargarMunicipios()
            val cambios = mutableListOf<Gasolinera>()
            for (gasolinera in pendientes) {
                val permiso = gasolinera.permiso ?: continue
                val completa = completarUbicacion(gasolinera, porPermiso[permiso])
                if (completa != gasolinera) cambios.add(completa)
            }
            if (cambios.isNotEmpty()) gasolineras.guardarImportadas(cambios)
        }
    }

    suspend fun guardarGasolinera(gasolinera: Gasolinera) {
        require(gasolinera.permiso == null) {
            "Las gasolineras de la API no pueden registrarse ni editarse manualmente"
        }
        require(validarGasolinera(gasolinera)) { "Verifica los datos de la gasolinera" }
        db.withTransaction {
            if (gasolinera.id == 0) {
                gasolineras.insertar(gasolinera)
            } else {
                val actual = requireNotNull(gasolineras.buscar(gasolinera.id)) {
                    "La gasolinera ya no está disponible"
                }
                require(actual.permiso == null) {
                    "Las gasolineras de la API no pueden editarse manualmente"
                }
                check(gasolineras.actualizar(gasolinera) == 1)
            }
        }
    }

    suspend fun eliminarGasolinera(id: Int) {
        val eliminadas = gasolineras.eliminarManual(id)
        require(eliminadas == 1) {
            "Solo se pueden eliminar gasolineras registradas manualmente que sigan en el catálogo"
        }
    }

    suspend fun guardarVehiculo(vehiculo: Vehiculo) {
        require(validarVehiculo(vehiculo)) { "Verifica el nombre, tipo y rendimiento en km/L" }
        db.withTransaction {
            val actuales = vehiculos.listar()
            val debeSerActivo = vehiculo.activo || actuales.none { it.activo && it.id != vehiculo.id }
            if (vehiculo.id == 0) {
                val nuevoId = vehiculos.insertar(vehiculo.copy(activo = debeSerActivo)).toInt()
                if (debeSerActivo) {
                    vehiculos.marcarActivo(nuevoId)
                }
            } else {
                require(vehiculos.actualizar(vehiculo.copy(activo = debeSerActivo)) == 1) {
                    "El vehículo ya no está disponible"
                }
                if (debeSerActivo) {
                    vehiculos.marcarActivo(vehiculo.id)
                }
            }
        }
    }

    suspend fun activarVehiculo(id: Int) {
        db.withTransaction {
            checkNotNull(vehiculos.buscar(id))
            vehiculos.marcarActivo(id)
        }
    }

    suspend fun eliminarVehiculo(id: Int) {
        db.withTransaction {
            val eliminado = vehiculos.buscar(id) ?: return@withTransaction
            check(vehiculos.eliminar(id) == 1)
            if (eliminado.activo) {
                val restante = vehiculos.listar().firstOrNull()
                if (restante != null) {
                    vehiculos.marcarActivo(restante.id)
                }
            }
        }
    }

    suspend fun guardarPreferencias(nuevas: PreferenciasUsuario) {
        require(validarPreferencias(nuevas)) { "Verifica las preferencias seleccionadas" }
        preferencias.guardar(nuevas.copy(id = 1))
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
        val municipios = cargarMunicipios()
        val fechaConsulta = System.currentTimeMillis()
        return db.withTransaction {
            val existentes = gasolineras.listarImportadas().associateBy { it.permiso }
            val actualizadas = descarga.map { datos ->
                val estacion = datos.estacion
                val guardada = existentes[estacion.permiso] ?: Gasolinera(
                    nombre = estacion.nombre,
                    permiso = estacion.permiso
                )
                val actual = completarUbicacion(guardada, municipios[estacion.permiso])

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

private fun completarUbicacion(gasolinera: Gasolinera, referencia: MunicipioEstacion?): Gasolinera {
    if (referencia == null) return gasolinera

    val municipio = if (gasolinera.municipio.isBlank()) referencia.nombre else gasolinera.municipio
    var entidad = gasolinera.entidadFederativa
    if (entidad.isBlank() && normalizarBusqueda(municipio)
            .equals(normalizarBusqueda(referencia.nombre), ignoreCase = true)
    ) {
        entidad = referencia.entidad
    }
    return gasolinera.copy(municipio = municipio, entidadFederativa = entidad)
}

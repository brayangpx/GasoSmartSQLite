package com.example.gazosmart.data

import android.content.Context
import androidx.room.withTransaction
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.model.Usuario
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.model.VisitaGasolinera
import com.example.gazosmart.normalizarBusqueda
import com.example.gazosmart.validarEvaluacion
import com.example.gazosmart.validarCoordenadas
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
    val usuarios: List<Usuario>,
    val usuarioActivo: Usuario,
    val vehiculos: List<Vehiculo>,
    val preferencias: PreferenciasUsuario,
    val visitas: List<VisitaGasolinera>,
    val destinos: List<DestinoViaje>
) {
    val vehiculoActivo: Vehiculo?
        get() = vehiculos.firstOrNull { it.activo }

    val combustibleActual: String
        get() = vehiculoActivo?.combustible ?: preferencias.combustibleHabitual

    val visitaActiva: VisitaGasolinera?
        get() = visitas.firstOrNull { it.salidaEn == null }

    val destinoActivo: DestinoViaje?
        get() = destinos.firstOrNull { it.activo }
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
    private val usuarios = db.usuarios()
    private val visitas = db.visitas()
    private val destinos = db.destinos()

    fun observarDatos(): Flow<DatosGasolineras> =
        db.invalidationTracker.createFlow(
            "gasolineras",
            "evaluaciones_servicio",
            "reportes_saturacion",
            "vehiculos",
            "preferencias_usuario",
            "usuarios",
            "visitas_gasolinera",
            "destinos_viaje"
        ).map {
            db.withTransaction {
                val usuario = obtenerUsuarioActivo()
                DatosGasolineras(
                    gasolineras = gasolineras.listar(),
                    evaluaciones = evaluaciones.listar(),
                    reportes = reportes.listar(),
                    usuarios = usuarios.listar(),
                    usuarioActivo = usuario,
                    vehiculos = vehiculos.listar(usuario.id),
                    preferencias = preferencias.obtener(usuario.id) ?: PreferenciasUsuario(usuarioID = usuario.id),
                    visitas = visitas.listar(usuario.id),
                    destinos = destinos.listar(usuario.id)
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
        require(validarVehiculo(vehiculo)) { "Verifica los datos del vehículo" }
        db.withTransaction {
            val usuarioID = exigirUsuarioActivo(vehiculo.usuarioID)
            val actuales = vehiculos.listar(usuarioID)
            require(vehiculo.id == 0 || actuales.any { it.id == vehiculo.id }) {
                "El vehículo ya no está disponible en este perfil"
            }
            val debeSerActivo = vehiculo.activo || actuales.none { it.activo && it.id != vehiculo.id }
            val actualizado = vehiculo.copy(activo = debeSerActivo)
            val id = if (vehiculo.id == 0) {
                vehiculos.insertar(actualizado).toInt()
            } else {
                vehiculos.actualizar(actualizado)
                vehiculo.id
            }
            if (debeSerActivo) {
                vehiculos.marcarActivo(id, usuarioID)
            }
        }
    }

    suspend fun activarVehiculo(id: Int) {
        db.withTransaction {
            val usuarioID = obtenerUsuarioActivo().id
            requireNotNull(vehiculos.buscar(id, usuarioID)) { "El vehículo ya no está disponible en este perfil" }
            vehiculos.marcarActivo(id, usuarioID)
        }
    }

    suspend fun eliminarVehiculo(id: Int) {
        db.withTransaction {
            val usuarioID = obtenerUsuarioActivo().id
            val eliminado = requireNotNull(vehiculos.buscar(id, usuarioID)) {
                "El vehículo ya no está disponible en este perfil"
            }
            vehiculos.eliminar(id, usuarioID)
            if (eliminado.activo) {
                val restante = vehiculos.listar(usuarioID).firstOrNull()
                if (restante != null) {
                    vehiculos.marcarActivo(restante.id, usuarioID)
                }
            }
        }
    }

    suspend fun guardarDestino(destino: DestinoViaje) {
        require(destino.nombre.isNotBlank() && destino.direccion.isNotBlank() &&
            validarCoordenadas(destino.latitud, destino.longitud)) { "Selecciona una dirección válida" }
        db.withTransaction {
            val usuarioID = exigirUsuarioActivo(destino.usuarioID)
            if (destino.id == 0) {
                if (destino.activo) limpiarDestinoActivo(usuarioID)
                require(destino.favorito || destino.activo)
                destinos.insertar(destino)
            } else {
                val anterior = requireNotNull(destinos.buscar(destino.id, usuarioID)?.takeIf { it.favorito }) {
                    "El destino guardado ya no está disponible"
                }
                destinos.actualizar(destino.copy(activo = anterior.activo, favorito = true))
            }
        }
    }

    suspend fun elegirDestino(usuarioID: Int, destinoID: Int? = null) {
        db.withTransaction {
            exigirUsuarioActivo(usuarioID)
            limpiarDestinoActivo(usuarioID)
            if (destinoID != null) {
                require(destinos.activarFavorito(destinoID, usuarioID) == 1) { "El destino ya no está disponible" }
            }
        }
    }

    suspend fun eliminarDestino(destino: DestinoViaje) {
        db.withTransaction {
            exigirUsuarioActivo(destino.usuarioID)
            require(destinos.eliminarFavorito(destino.id, destino.usuarioID) == 1) { "El destino ya no está disponible" }
        }
    }

    private suspend fun limpiarDestinoActivo(usuarioID: Int) {
        destinos.eliminarTemporales(usuarioID)
        destinos.desactivar(usuarioID)
    }

    suspend fun guardarPreferencias(nuevas: PreferenciasUsuario) {
        require(validarPreferencias(nuevas)) { "Verifica las preferencias seleccionadas" }
        db.withTransaction {
            exigirUsuarioActivo(nuevas.usuarioID)
            preferencias.guardar(nuevas)
        }
    }

    suspend fun guardarPerfil(alias: String, usuarioID: Int? = null) {
        val nombre = alias.trim()
        require(nombre.length in 1..40) { "Ingresa un alias de 1 a 40 caracteres" }
        db.withTransaction {
            require(usuarios.listar().none { it.id != usuarioID && it.alias.equals(nombre, ignoreCase = true) }) {
                "Ese nombre ya está en uso"
            }
            if (usuarioID == null) {
                obtenerUsuarioActivo()
                val id = usuarios.insertar(Usuario(alias = nombre)).toInt()
                usuarios.marcarActivo(id)
            } else {
                exigirUsuarioActivo(usuarioID)
                usuarios.cambiarAlias(usuarioID, nombre)
            }
        }
    }

    suspend fun cambiarPerfil(id: Int) {
        db.withTransaction {
            require(usuarios.listar().any { it.id == id }) { "El perfil ya no está disponible" }
            usuarios.marcarActivo(id)
        }
    }

    fun observarVisitaActiva(usuarioID: Int): Flow<VisitaGasolinera?> = visitas.observarActiva(usuarioID)

    fun observarUsuarioActivo(): Flow<Int?> = usuarios.observarActivo()

    suspend fun buscarGasolinera(id: Int): Gasolinera? = gasolineras.buscar(id)

    suspend fun iniciarVisita(usuarioID: Int, gasolineraID: Int, llegadaEn: Long = System.currentTimeMillis()) {
        db.withTransaction {
            exigirUsuarioActivo(usuarioID)
            require(!visitas.tieneActiva(usuarioID)) { "Finaliza la visita en curso antes de iniciar otra" }
            requireNotNull(gasolineras.buscar(gasolineraID)) { "La gasolinera ya no está disponible" }
            visitas.insertar(VisitaGasolinera(usuarioID = usuarioID, gasolineraID = gasolineraID, llegadaEn = llegadaEn))
        }
    }

    suspend fun finalizarVisita(usuarioID: Int, visitaID: Long, salidaEn: Long = System.currentTimeMillis()) {
        db.withTransaction {
            exigirUsuarioActivo(usuarioID)
            require(visitas.finalizar(visitaID, usuarioID, salidaEn) == 1) { "La visita ya no está en curso" }
        }
    }

    private suspend fun obtenerUsuarioActivo(): Usuario {
        usuarios.buscarActivo()?.let { return it }
        val perfil = Usuario(alias = "Mi perfil", activo = true)
        return perfil.copy(id = usuarios.insertar(perfil).toInt())
    }

    private suspend fun exigirUsuarioActivo(usuarioID: Int): Int {
        require(obtenerUsuarioActivo().id == usuarioID) { "El perfil activo cambió. Intenta de nuevo" }
        return usuarioID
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

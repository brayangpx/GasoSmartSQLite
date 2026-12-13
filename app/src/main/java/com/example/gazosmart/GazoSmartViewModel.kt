package com.example.gazosmart

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gazosmart.data.DatosGasolineras
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.model.Vehiculo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class AccionGuardada {
    GASOLINERA_REGISTRADA,
    GASOLINERA_EDITADA,
    GASOLINERA_ELIMINADA,
    EVALUACION_REGISTRADA,
    REPORTE_REGISTRADO,
    VEHICULO_GUARDADO,
    PERFIL_GUARDADO,
    DESTINO_GUARDADO,
    DESTINO_SELECCIONADO
}

internal class ResultadoGuardado(
    val mensaje: String,
    val accion: AccionGuardada? = null,
    val gasolineraId: Int? = null
)

internal data class GazoSmartUiState(
    val datos: DatosGasolineras? = null,
    val errorCarga: Boolean = false,
    val guardando: Boolean = false,
    val actualizandoPrecios: Boolean = false,
    val mensajeActualizacion: String? = null,
    val errorActualizacion: Boolean = false,
    val resultadoGuardado: ResultadoGuardado? = null
)

internal class GazoSmartViewModel(
    private val repositorio: GasolineraRepository
) : ViewModel() {
    private val _estado = MutableStateFlow(GazoSmartUiState())
    val estado = _estado.asStateFlow()
    private var consultaLocal: Job? = null

    init {
        cargarDatos()
    }

    fun cargarDatos() {
        if (consultaLocal?.isActive == true) return
        consultaLocal = viewModelScope.launch {
            _estado.update { it.copy(errorCarga = false) }
            try {
                repositorio.completarMunicipiosGuardados()
                repositorio.observarDatos().collect { datos ->
                    _estado.update { it.copy(datos = datos) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("GazoSmart", "Error al leer la base de datos", e)
                _estado.update { it.copy(errorCarga = true) }
            }
        }
    }

    fun guardarGasolinera(gasolinera: Gasolinera) {
        val esNueva = gasolinera.id == 0
        val mensaje = if (esNueva) "Gasolinera manual registrada" else "Gasolinera modificada"
        val accion = if (esNueva) AccionGuardada.GASOLINERA_REGISTRADA else AccionGuardada.GASOLINERA_EDITADA
        guardar(mensaje, accion, gasolinera.id) { repositorio.guardarGasolinera(gasolinera) }
    }

    fun eliminarGasolinera(id: Int) {
        guardar("Gasolinera eliminada", AccionGuardada.GASOLINERA_ELIMINADA, id) {
            repositorio.eliminarGasolinera(id)
        }
    }

    fun guardarEvaluacion(evaluacion: EvaluacionServicio) {
        guardar("Evaluación registrada", AccionGuardada.EVALUACION_REGISTRADA) {
            repositorio.guardarEvaluacion(evaluacion)
        }
    }

    fun guardarReporte(reporte: ReporteSaturacion) {
        guardar("Reporte registrado", AccionGuardada.REPORTE_REGISTRADO) {
            repositorio.guardarReporte(reporte)
        }
    }

    fun guardarVehiculo(vehiculo: Vehiculo) {
        val mensaje = if (vehiculo.id == 0) "Vehículo registrado" else "Vehículo actualizado"
        guardar(mensaje, AccionGuardada.VEHICULO_GUARDADO) { repositorio.guardarVehiculo(vehiculo) }
    }

    fun activarVehiculo(vehiculo: Vehiculo) {
        guardar("${vehiculo.nombre} ahora es tu vehículo activo") {
            repositorio.activarVehiculo(vehiculo.id)
        }
    }

    fun eliminarVehiculo(vehiculo: Vehiculo) {
        guardar("Vehículo eliminado") { repositorio.eliminarVehiculo(vehiculo.id) }
    }

    fun guardarPreferencias(preferencias: PreferenciasUsuario) {
        guardar { repositorio.guardarPreferencias(preferencias) }
    }

    fun guardarDestino(destino: DestinoViaje) {
        val mensaje = if (destino.favorito) "Destino guardado" else "Destino seleccionado para este viaje"
        val accion = if (destino.id == 0) AccionGuardada.DESTINO_SELECCIONADO else AccionGuardada.DESTINO_GUARDADO
        guardar(mensaje, accion) { repositorio.guardarDestino(destino) }
    }

    fun elegirDestino(usuarioID: Int, destinoID: Int?) {
        if (destinoID == null) {
            guardar("Destino del viaje quitado") { repositorio.elegirDestino(usuarioID) }
        } else {
            guardar("Destino seleccionado", AccionGuardada.DESTINO_SELECCIONADO) {
                repositorio.elegirDestino(usuarioID, destinoID)
            }
        }
    }

    fun eliminarDestino(destino: DestinoViaje) {
        guardar("Destino habitual eliminado") { repositorio.eliminarDestino(destino) }
    }

    fun guardarPerfil(alias: String, usuarioID: Int?) {
        val mensaje = if (usuarioID == null) "Perfil creado" else "Nombre del perfil actualizado"
        guardar(mensaje, AccionGuardada.PERFIL_GUARDADO) { repositorio.guardarPerfil(alias, usuarioID) }
    }

    fun cambiarPerfil(id: Int) {
        guardar { repositorio.cambiarPerfil(id) }
    }

    fun iniciarVisita(usuarioID: Int, gasolineraID: Int) {
        guardar { repositorio.iniciarVisita(usuarioID, gasolineraID) }
    }

    fun finalizarVisita(usuarioID: Int, visitaID: Long) {
        guardar("Visita guardada") { repositorio.finalizarVisita(usuarioID, visitaID) }
    }

    fun atenderResultado(resultado: ResultadoGuardado) {
        _estado.update {
            if (it.resultadoGuardado === resultado) it.copy(resultadoGuardado = null) else it
        }
    }

    private fun guardar(
        mensaje: String? = null,
        accion: AccionGuardada? = null,
        gasolineraId: Int? = null,
        operacion: suspend () -> Unit
    ) {
        if (_estado.value.guardando) return
        _estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            val resultado = try {
                operacion()
                mensaje?.let { ResultadoGuardado(it, accion, gasolineraId) }
            } catch (e: CancellationException) {
                _estado.update { it.copy(guardando = false) }
                throw e
            } catch (e: IllegalArgumentException) {
                ResultadoGuardado(e.message ?: "Verifica los datos")
            } catch (e: Exception) {
                Log.e("GazoSmart", "Error al guardar los datos", e)
                ResultadoGuardado("No se pudo guardar el cambio")
            }
            _estado.update {
                it.copy(guardando = false, resultadoGuardado = resultado ?: it.resultadoGuardado)
            }
        }
    }

    fun actualizarPrecios() {
        if (_estado.value.actualizandoPrecios) return
        _estado.update {
            it.copy(actualizandoPrecios = true, mensajeActualizacion = null, errorActualizacion = false)
        }
        viewModelScope.launch {
            try {
                val resultado = repositorio.actualizarPrecios()
                val porConfirmar = resultado.estacionesConPreciosPorConfirmar
                val mensaje = "${resultado.estaciones} estaciones actualizadas" +
                    if (porConfirmar > 0) " · $porConfirmar con precios por confirmar" else ""
                _estado.update { it.copy(mensajeActualizacion = mensaje) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("GazoSmart", "Error al actualizar precios de la CNE", e)
                val mensaje = if (_estado.value.datos?.gasolineras?.isNotEmpty() == true) {
                    "No se pudo consultar la CNE. Puedes seguir viendo los datos guardados sin conexión."
                } else {
                    "No se pudo consultar la CNE. Revisa la conexión e inténtalo de nuevo."
                }
                _estado.update { it.copy(mensajeActualizacion = mensaje, errorActualizacion = true) }
            } finally {
                _estado.update { it.copy(actualizandoPrecios = false) }
            }
        }
    }
}

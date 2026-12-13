package com.example.gazosmart.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.gazosmart.CoordenadaUsuario
import com.example.gazosmart.ErrorCostoPorCarretera
import com.example.gazosmart.MENOR_COSTO_TOTAL
import com.example.gazosmart.NarradorVoz
import com.example.gazosmart.abrirRutaGoogleMaps
import com.example.gazosmart.armarPlaticaRutaRapida
import com.example.gazosmart.consultarCostosPorCarretera
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.obtenerUbicacionActual
import com.example.gazosmart.seleccionarEstacionPorPrioridad
import com.example.gazosmart.tienePermisoUbicacion
import com.example.gazosmart.validarLitrosHabituales
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DialogoBusquedaRapida(
    gasolineras: List<Gasolinera>,
    preferencias: PreferenciasUsuario,
    combustible: String,
    vehiculoActivo: Vehiculo?,
    ubicacionActual: CoordenadaUsuario?,
    narrador: NarradorVoz,
    onUbicacionObtenida: (CoordenadaUsuario) -> Unit,
    onCerrar: () -> Unit,
    destinoActivo: DestinoViaje? = null,
    enVentanaPropia: Boolean = false,
    onPrepararSeleccion: suspend () -> Boolean = { true },
    onRutaAbierta: () -> Unit = onCerrar,
    onAbrirCatalogo: () -> Unit,
    onConfigurarVehiculo: () -> Unit
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    var procesando by remember { mutableStateOf(false) }
    var prioridadPendientePermiso by rememberSaveable { mutableStateOf<String?>(null) }
    var radioPendientePermiso by rememberSaveable { mutableStateOf(preferencias.radioBusquedaKm) }
    var mensajeError by remember { mutableStateOf<String?>(null) }
    var prioridadParaAmpliar by remember { mutableStateOf<String?>(null) }
    var sugerirVehiculo by remember { mutableStateOf(false) }
    val litros = vehiculoActivo?.litrosHabituales?.takeIf(::validarLitrosHabituales)
    val radio = preferencias.radioBusquedaKm
    val radioAmpliado = radio * 2.5
    val numero = remember {
        NumberFormat.getNumberInstance(Locale.forLanguageTag("es-MX")).apply { maximumFractionDigits = 2 }
    }

    fun avisar(mensaje: String) {
        mensajeError = mensaje
        if (preferencias.vozAutomatica) narrador.hablar(mensaje)
    }

    fun sinEstaciones(prioridad: String, radioActual: Double) {
        prioridadParaAmpliar = prioridad.takeIf { radioActual == radio }
        avisar("No encontramos gasolineras con ubicación y precio de $combustible en ${numero.format(radioActual)} km.")
    }

    suspend fun abrirMenorCosto(vehiculo: Vehiculo, litros: Double, radioActual: Double) {
        val comparacion = try {
            consultarCostosPorCarretera(
                contexto = contexto,
                lista = gasolineras,
                combustible = combustible,
                radioBusquedaKm = radioActual,
                litros = litros,
                rendimiento = vehiculo.rendimientoKmPorLitro,
                ubicacionPrevia = ubicacionActual,
                destinoActivo = destinoActivo,
                onUbicacionActualizada = onUbicacionObtenida
            )
        } catch (error: ErrorCostoPorCarretera) {
            if (error.sinEstacionesEnRadio) sinEstaciones(MENOR_COSTO_TOTAL, radioActual)
            else avisar(error.message.orEmpty())
            return
        }
        val recomendada = comparacion.recomendada
        val ahorro = comparacion.ahorroMxn

        val referencia = if (destinoActivo == null) "la más cercana por carretera" else "la que menos desvía tu viaje"
        val detalle = when {
            ahorro >= 0.01 -> "Ahorras unos ${numero.format(ahorro)} pesos frente a $referencia."
            comparacion.estaciones.size == 1 -> "Es la única estación con ruta y precio disponibles."
            else -> "Es la opción con menor costo estimado y el recorrido más corto en caso de empate."
        }
        val mensaje = "${recomendada.gasolinera.nombre}. Para ${numero.format(litros)} litros, " +
            "el costo estimado es de ${numero.format(recomendada.totalMxn)} pesos. $detalle"
        if (abrirRutaGoogleMaps(contexto, recomendada.gasolinera, preferencias.usuarioID, destinoActivo)) {
            val resumen = "${numero.format(litros)} L · \$${numero.format(recomendada.totalMxn)} estimados" +
                if (ahorro >= 0.01) "\nAhorras aprox. \$${numero.format(ahorro)}" else ""
            Toast.makeText(contexto, resumen, Toast.LENGTH_LONG).show()
            if (preferencias.vozAutomatica) narrador.hablar(mensaje, recomendada.gasolinera.id)
            onRutaAbierta()
        }
    }

    fun ejecutarSeleccion(prioridadElegida: String, radioActual: Double) {
        if (procesando) return
        val porCosto = prioridadElegida == MENOR_COSTO_TOTAL
        procesando = true
        mensajeError = null
        scope.launch {
            try {
                if (porCosto && vehiculoActivo != null && litros != null) {
                    abrirMenorCosto(vehiculoActivo, litros, radioActual)
                    return@launch
                }
                val coord = if (ubicacionActual != null &&
                    System.currentTimeMillis() - ubicacionActual.marcaTiempo in 0..60_000L
                ) {
                    ubicacionActual
                } else {
                    obtenerUbicacionActual(contexto, maxAntiguedadCacheMs = 60_000L)?.also(onUbicacionObtenida)
                }

                if (coord == null) {
                    avisar("No se pudo obtener tu ubicación GPS. Activa la ubicación del teléfono e inténtalo de nuevo.")
                    return@launch
                }

                val recomendacion = seleccionarEstacionPorPrioridad(
                    lista = gasolineras,
                    latUsuario = coord.latitud,
                    lonUsuario = coord.longitud,
                    combustible = combustible,
                    prioridad = prioridadElegida,
                    radioBusquedaKm = radioActual
                )

                if (recomendacion == null) {
                    sinEstaciones(prioridadElegida, radioActual)
                    return@launch
                }

                if (preferencias.vozAutomatica) {
                    val guion = armarPlaticaRutaRapida(
                        recomendacion = recomendacion,
                        combustible = combustible,
                        prioridad = prioridadElegida,
                        vehiculoActivo = vehiculoActivo
                    )
                    narrador.hablar(guion, recomendacion.gasolinera.id)
                }

                if (abrirRutaGoogleMaps(contexto, recomendacion.gasolinera, preferencias.usuarioID)) onRutaAbierta()
            } finally {
                procesando = false
            }
        }
    }

    val lanzadorPermiso = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val pendiente = prioridadPendientePermiso
        prioridadPendientePermiso = null
        if (concedido && pendiente != null) {
            ejecutarSeleccion(pendiente, radioPendientePermiso)
        } else {
            mensajeError = "Se necesita permiso de ubicación para recomendar una gasolinera cercana."
        }
    }

    fun abrirAjuste(accion: () -> Unit) {
        if (procesando) return
        scope.launch {
            procesando = true
            try {
                if (onPrepararSeleccion()) accion()
                else mensajeError = "Desbloquea el teléfono para continuar."
            } finally {
                procesando = false
            }
        }
    }

    fun alTocarOpcion(prioridad: String, radioActual: Double = radio) {
        if (procesando || prioridadPendientePermiso != null) return
        sugerirVehiculo = prioridad == MENOR_COSTO_TOTAL && litros == null
        prioridadParaAmpliar = null
        mensajeError = null
        if (sugerirVehiculo) {
            mensajeError = "Configura el vehículo activo y los litros que sueles cargar para estimar el costo."
            return
        }
        procesando = true
        scope.launch {
            val puedeContinuar = onPrepararSeleccion()
            procesando = false
            if (!puedeContinuar) {
                mensajeError = "Desbloquea el teléfono para iniciar la ruta."
            } else if (tienePermisoUbicacion(contexto)) {
                ejecutarSeleccion(prioridad, radioActual)
            } else {
                prioridadPendientePermiso = prioridad
                radioPendientePermiso = radioActual
                lanzadorPermiso.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    val contenido: @Composable () -> Unit = {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Búsqueda rápida", modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = onCerrar) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Combustible: $combustible" +
                                (vehiculoActivo?.takeUnless { enVentanaPropia }?.let { " · ${it.nombre}" } ?: ""),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            if (litros == null) "Radio de búsqueda: ${numero.format(radio)} km"
                            else "${numero.format(litros)} L por carga · Radio: ${numero.format(radio)} km",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (destinoActivo != null) {
                            Text(
                                if (enVentanaPropia) "Carga + traslado usa el destino del viaje."
                                else "Destino para carga + traslado: ${destinoActivo.nombre}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            "Úsala con el vehículo detenido o con ayuda de un acompañante.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                if (procesando) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Buscando gasolinera…")
                    }
                } else if (gasolineras.isEmpty()) {
                    Text("Descarga precios para buscar gasolineras cerca de ti.")
                    FilledTonalButton(onClick = { abrirAjuste(onAbrirCatalogo) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Descargar precios")
                    }
                } else {
                    FilledTonalButton(
                        onClick = { alTocarOpcion("Menor precio") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
                    ) {
                        Icon(Icons.Default.AttachMoney, contentDescription = null, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Precio por litro", style = MaterialTheme.typography.titleMedium)
                    }

                    FilledTonalButton(
                        onClick = { alTocarOpcion("Menor distancia") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
                    ) {
                        Icon(Icons.Default.NearMe, contentDescription = null, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Más cercana", style = MaterialTheme.typography.titleMedium)
                    }

                    FilledTonalButton(
                        onClick = { alTocarOpcion(MENOR_COSTO_TOTAL) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
                    ) {
                        Text("Carga + traslado", style = MaterialTheme.typography.titleMedium)
                    }
                }

                mensajeError?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (sugerirVehiculo && !procesando) {
                    TextButton(onClick = { abrirAjuste(onConfigurarVehiculo) }) { Text("Configurar vehículo") }
                }
                prioridadParaAmpliar?.let { prioridad ->
                    TextButton(onClick = { alTocarOpcion(prioridad, radioAmpliado) }) {
                        Text("Ampliar búsqueda a ${numero.format(radioAmpliado)} km")
                    }
                }
            }
        }
    }
    if (enVentanaPropia) {
        contenido()
    } else {
        Dialog(
            onDismissRequest = onCerrar,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(Modifier.verticalScroll(rememberScrollState())) { contenido() }
        }
    }
}

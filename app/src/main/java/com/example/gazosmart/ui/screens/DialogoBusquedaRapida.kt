package com.example.gazosmart.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.gazosmart.NarradorVoz
import com.example.gazosmart.abrirRutaGoogleMaps
import com.example.gazosmart.armarPlaticaRutaRapida
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.obtenerUbicacionActual
import com.example.gazosmart.seleccionarEstacionPorPrioridad
import com.example.gazosmart.tienePermisoUbicacion
import kotlinx.coroutines.launch

@Composable
fun DialogoBusquedaRapida(
    gasolineras: List<Gasolinera>,
    preferencias: PreferenciasUsuario,
    vehiculoActivo: Vehiculo?,
    ubicacionActual: CoordenadaUsuario?,
    narrador: NarradorVoz,
    onUbicacionObtenida: (CoordenadaUsuario) -> Unit,
    onCerrar: () -> Unit,
    enVentanaPropia: Boolean = false,
    onPrepararSeleccion: suspend () -> Boolean = { true },
    onRutaAbierta: () -> Unit = onCerrar
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    var procesando by remember { mutableStateOf(false) }
    var prioridadPendientePermiso by rememberSaveable { mutableStateOf<String?>(null) }
    var mensajeError by remember { mutableStateOf<String?>(null) }

    fun ejecutarSeleccion(prioridadElegida: String) {
        if (procesando) return
        procesando = true
        mensajeError = null
        scope.launch {
            val coord = if (ubicacionActual != null &&
                System.currentTimeMillis() - ubicacionActual.marcaTiempo < 60_000L
            ) {
                ubicacionActual
            } else {
                obtenerUbicacionActual(contexto)?.also(onUbicacionObtenida) ?: ubicacionActual
            }

            if (coord == null) {
                procesando = false
                val aviso = "No se pudo obtener tu ubicación GPS. Activa la ubicación del teléfono e inténtalo de nuevo."
                mensajeError = aviso
                if (preferencias.vozAutomatica) narrador.hablar(aviso)
                return@launch
            }

            val recomendacion = seleccionarEstacionPorPrioridad(
                lista = gasolineras,
                latUsuario = coord.latitud,
                lonUsuario = coord.longitud,
                combustible = preferencias.combustibleHabitual,
                prioridad = prioridadElegida,
                radioBusquedaKm = preferencias.radioBusquedaKm
            )

            procesando = false
            if (recomendacion == null) {
                val aviso = "No hay gasolineras activas con coordenadas y precio de ${preferencias.combustibleHabitual}. " +
                    "Descarga estaciones en el Catálogo o registra una estación con ubicación."
                mensajeError = aviso
                if (preferencias.vozAutomatica) narrador.hablar(aviso)
                return@launch
            }

            if (preferencias.vozAutomatica) {
                val guion = armarPlaticaRutaRapida(
                    recomendacion = recomendacion,
                    combustible = preferencias.combustibleHabitual,
                    prioridad = prioridadElegida,
                    vehiculoActivo = vehiculoActivo
                )
                narrador.hablar(guion, recomendacion.gasolinera.id)
            }

            if (abrirRutaGoogleMaps(contexto, recomendacion.gasolinera)) onRutaAbierta()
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
            ejecutarSeleccion(pendiente)
        } else {
            mensajeError = "Se necesita permiso de ubicación para recomendar una gasolinera cercana."
        }
    }

    fun alTocarOpcion(prioridad: String) {
        if (procesando || prioridadPendientePermiso != null) return
        procesando = true
        mensajeError = null
        scope.launch {
            val puedeContinuar = onPrepararSeleccion()
            procesando = false
            if (!puedeContinuar) {
                mensajeError = "Desbloquea el teléfono para iniciar la ruta."
            } else if (tienePermisoUbicacion(contexto)) {
                ejecutarSeleccion(prioridad)
            } else {
                prioridadPendientePermiso = prioridad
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
                    Text("Búsqueda rápida", style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = { if (!procesando) onCerrar() }) {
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
                            "Combustible: ${preferencias.combustibleHabitual}" +
                                (vehiculoActivo?.takeUnless { enVentanaPropia }?.let { " · ${it.nombre}" } ?: ""),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            "Realiza esta selección con el vehículo detenido o con ayuda de un acompañante. Un toque abrirá Google Maps.",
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
                        Text("Localizando mejor estación y trazando ruta…")
                    }
                } else {
                    val prefierePrecio = preferencias.prioridadBusqueda == "Menor precio"

                    // Únicamente las dos opciones definidas en el documento (sección 2.4):
                    // 1. Menor precio
                    if (prefierePrecio) {
                        Button(
                            onClick = { alTocarOpcion("Menor precio") },
                            modifier = Modifier.fillMaxWidth().height(72.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                        ) {
                            Icon(Icons.Default.AttachMoney, contentDescription = null, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Menor precio ★",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = { alTocarOpcion("Menor precio") },
                            modifier = Modifier.fillMaxWidth().height(72.dp)
                        ) {
                            Icon(Icons.Default.AttachMoney, contentDescription = null, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Menor precio",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }

                    // 2. Menor distancia
                    if (!prefierePrecio) {
                        Button(
                            onClick = { alTocarOpcion("Menor distancia") },
                            modifier = Modifier.fillMaxWidth().height(72.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                        ) {
                            Icon(Icons.Default.NearMe, contentDescription = null, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Menor distancia ★",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = { alTocarOpcion("Menor distancia") },
                            modifier = Modifier.fillMaxWidth().height(72.dp)
                        ) {
                            Icon(Icons.Default.NearMe, contentDescription = null, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Menor distancia",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                }

                if (mensajeError != null) {
                    Text(
                        mensajeError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
    if (enVentanaPropia) {
        contenido()
    } else {
        Dialog(
            onDismissRequest = { if (!procesando) onCerrar() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            content = contenido
        )
    }
}

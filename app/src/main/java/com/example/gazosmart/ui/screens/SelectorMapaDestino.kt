package com.example.gazosmart.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.gazosmart.PuntoRuta
import com.example.gazosmart.obtenerUbicacionActual
import com.example.gazosmart.tienePermisoUbicacion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView

private const val ESTILO_MAPA = "https://tiles.openfreemap.org/styles/liberty"

@Composable
internal fun SelectorMapaDestino(
    centroInicial: PuntoRuta?,
    permitirFavorito: Boolean,
    onElegir: (PuntoRuta, Boolean) -> Unit,
    onCerrar: () -> Unit
) {
    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize()) {
            MapaDestino(centroInicial, permitirFavorito, onElegir, onCerrar)
        }
    }
}

@Composable
private fun MapaDestino(
    centroInicial: PuntoRuta?,
    permitirFavorito: Boolean,
    onElegir: (PuntoRuta, Boolean) -> Unit,
    onCerrar: () -> Unit
) {
    val contexto = LocalContext.current
    val cicloDeVida = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val vista = remember(contexto) {
        MapLibre.getInstance(contexto.applicationContext)
        val opciones = MapLibreMapOptions.createFromAttributes(contexto).textureMode(true)
        MapView(contexto, opciones).apply { onCreate(null) }
    }
    var mapa by remember { mutableStateOf<MapLibreMap?>(null) }
    var latitud by rememberSaveable { mutableStateOf(centroInicial?.latitud ?: 23.6) }
    var longitud by rememberSaveable { mutableStateOf(centroInicial?.longitud ?: -102.5) }
    var zoom by rememberSaveable { mutableStateOf(if (centroInicial == null) 5.0 else 16.0) }
    var intentoCarga by remember { mutableStateOf(0) }
    var mapaCargado by remember { mutableStateOf(false) }
    var errorMapa by remember { mutableStateOf(false) }
    var moviendoMapa by remember { mutableStateOf(false) }
    var buscandoUbicacion by remember { mutableStateOf(false) }
    var avisoUbicacion by remember { mutableStateOf<String?>(null) }

    DisposableEffect(vista, cicloDeVida) {
        val observador = LifecycleEventObserver { _, evento ->
            when (evento) {
                Lifecycle.Event.ON_START -> vista.onStart()
                Lifecycle.Event.ON_RESUME -> vista.onResume()
                Lifecycle.Event.ON_PAUSE -> vista.onPause()
                Lifecycle.Event.ON_STOP -> vista.onStop()
                else -> Unit
            }
        }
        cicloDeVida.addObserver(observador)
        vista.addOnDidFailLoadingMapListener {
            if (!mapaCargado) errorMapa = true
        }
        vista.getMapAsync { mapaLibre ->
            mapaLibre.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(latitud, longitud), zoom))
            mapaLibre.addOnCameraMoveStartedListener { moviendoMapa = true }
            mapaLibre.addOnCameraIdleListener {
                mapaLibre.cameraPosition.target?.wrap()?.let { centro ->
                    latitud = centro.latitude
                    longitud = centro.longitude
                    zoom = mapaLibre.cameraPosition.zoom
                }
                moviendoMapa = false
            }
            mapa = mapaLibre
        }
        onDispose {
            cicloDeVida.removeObserver(observador)
            if (cicloDeVida.currentState.isAtLeast(Lifecycle.State.RESUMED)) vista.onPause()
            if (cicloDeVida.currentState.isAtLeast(Lifecycle.State.STARTED)) vista.onStop()
            vista.onDestroy()
        }
    }

    LaunchedEffect(mapa, intentoCarga) {
        val mapaLibre = mapa ?: return@LaunchedEffect
        mapaCargado = false
        errorMapa = false
        mapaLibre.setStyle(ESTILO_MAPA) {
            mapaCargado = true
            errorMapa = false
        }
        delay(15_000)
        if (!mapaCargado) errorMapa = true
    }

    fun centrarEnMiUbicacion() {
        buscandoUbicacion = true
        avisoUbicacion = null
        scope.launch {
            try {
                val ubicacion = obtenerUbicacionActual(contexto)
                if (ubicacion == null) {
                    avisoUbicacion = "Activa la ubicación del teléfono o mueve el mapa manualmente."
                } else {
                    mapa?.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(LatLng(ubicacion.latitud, ubicacion.longitud), 16.0)
                    )
                }
            } finally {
                buscandoUbicacion = false
            }
        }
    }

    val permisoUbicacion = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (tienePermisoUbicacion(contexto)) centrarEnMiUbicacion()
        else avisoUbicacion = "Puedes mover el mapa manualmente para elegir el destino."
    }

    val puedeConfirmar = mapaCargado && !moviendoMapa && !buscandoUbicacion
    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Elegir destino en el mapa", style = MaterialTheme.typography.titleLarge)
        Text("Mueve el mapa hasta dejar el pin sobre el destino.", style = MaterialTheme.typography.bodyMedium)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AndroidView(factory = { vista }, modifier = Modifier.fillMaxSize())
            when {
                mapaCargado -> Icon(
                    imageVector = Icons.Default.Place,
                    contentDescription = "Pin del destino",
                    tint = Color(0xFFB3261E),
                    modifier = Modifier.offset(y = (-16).dp).size(38.dp)
                )
                errorMapa -> Surface(shape = MaterialTheme.shapes.medium, tonalElevation = 4.dp) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No se pudo cargar el mapa.")
                        TextButton(onClick = { intentoCarga++ }) { Text("Reintentar") }
                    }
                }
                else -> CircularProgressIndicator()
            }
        }
        avisoUbicacion?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onCerrar) { Text("Cancelar") }
            TextButton(
                onClick = {
                    if (tienePermisoUbicacion(contexto)) centrarEnMiUbicacion()
                    else permisoUbicacion.launch(
                        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                    )
                },
                enabled = mapaCargado && !buscandoUbicacion
            ) { Text(if (buscandoUbicacion) "Localizando…" else "Mi ubicación") }
        }
        Button(
            onClick = { onElegir(PuntoRuta(latitud, longitud), false) },
            enabled = puedeConfirmar,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Usar este punto") }
        if (permitirFavorito) {
            TextButton(
                onClick = { onElegir(PuntoRuta(latitud, longitud), true) },
                enabled = puedeConfirmar,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Guardar como favorito") }
        }
    }
}

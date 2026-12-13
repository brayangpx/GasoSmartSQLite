package com.example.gazosmart.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.example.gazosmart.CoordenadaUsuario
import com.example.gazosmart.MENOR_COSTO_TOTAL
import com.example.gazosmart.ResumenVisitasEstacion
import com.example.gazosmart.distanciaEstacionKm
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.obtenerRecomendacion
import com.example.gazosmart.obtenerUbicacionActual
import com.example.gazosmart.tienePermisoUbicacion
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PantallaRecomendaciones(
    listaGasolineras: List<Gasolinera>,
    listaEvaluaciones: List<EvaluacionServicio>,
    listaReportes: List<ReporteSaturacion>,
    preferencias: PreferenciasUsuario = PreferenciasUsuario(),
    combustibleHabitual: String = preferencias.combustibleHabitual,
    vehiculoActivo: Vehiculo? = null,
    ubicacionUsuario: CoordenadaUsuario? = null,
    destinoActivo: DestinoViaje? = null,
    resumenesVisitas: Map<Int, ResumenVisitasEstacion> = emptyMap(),
    estacionHablandoId: Int? = null,
    onUbicacionActualizada: (CoordenadaUsuario) -> Unit = {},
    onPlaticarEstacion: (Gasolinera) -> Unit = {},
    onVerDetalle: (Gasolinera) -> Unit = {}
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()

    var criterio by rememberSaveable(preferencias.prioridadBusqueda) {
        mutableStateOf(preferencias.prioridadBusqueda)
    }
    var combustible by rememberSaveable(combustibleHabitual) {
        mutableStateOf(combustibleHabitual)
    }
    var mostrarResultado by rememberSaveable { mutableStateOf(true) }
    var buscandoGps by remember { mutableStateOf(false) }

    val enfoque = LocalFocusManager.current

    val opciones = listOf(
        "Menor precio" to "Menor precio",
        "Menor distancia" to "Menor distancia",
        MENOR_COSTO_TOTAL to "Menor costo total",
        "Mejor atención" to "Mejor atención",
        "Menor espera" to "Menor espera"
    )

    fun refrescarUbicacion() {
        if (buscandoGps) return
        buscandoGps = true
        scope.launch {
            try {
                obtenerUbicacionActual(contexto)?.let(onUbicacionActualizada)
            } finally {
                buscandoGps = false
            }
        }
    }

    val lanzadorPermiso = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        if (permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            refrescarUbicacion()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (criterio != MENOR_COSTO_TOTAL) Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (ubicacionUsuario != null) {
                        "Ubicación GPS activa · Zona de búsqueda: ${preferencias.radioBusquedaKm.toInt()} km"
                    } else {
                        "Ubicación GPS sin activar (se comparará todo el catálogo)"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
                FilledTonalButton(
                    onClick = {
                        if (tienePermisoUbicacion(contexto)) {
                            refrescarUbicacion()
                        } else {
                            lanzadorPermiso.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    enabled = !buscandoGps,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            buscandoGps -> "Actualizando ubicación…"
                            ubicacionUsuario != null -> "Actualizar mi ubicación GPS"
                            else -> "Usar mi ubicación actual para recomendar"
                        }
                    )
                }
            }
        }

        Column {
            Text("¿Qué quieres priorizar?", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((opcion, texto) in opciones) {
                    FilterChip(
                        selected = criterio == opcion,
                        label = { Text(texto) },
                        onClick = { criterio = opcion }
                    )
                }
            }
            if (criterio != MENOR_COSTO_TOTAL) Text(
                when (criterio) {
                    "Menor distancia" -> "Recomienda la gasolinera más cercana a tu ubicación con el combustible elegido."
                    "Mejor atención" -> "Usa las evaluaciones guardadas en este teléfono."
                    "Menor espera" -> "Usa los reportes recientes de espera guardados en este teléfono."
                    else -> "Busca el precio más bajo dentro de tu zona cercana (${preferencias.radioBusquedaKm.toInt()} km)."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (criterio == MENOR_COSTO_TOTAL) {
            PanelCostoPorCarretera(
                gasolineras = listaGasolineras,
                preferencias = preferencias,
                combustible = combustible,
                onCambiarCombustible = { combustible = it },
                vehiculoActivo = vehiculoActivo,
                ubicacionUsuario = ubicacionUsuario,
                destinoActivo = destinoActivo,
                resumenesVisitas = resumenesVisitas,
                onUbicacionActualizada = onUbicacionActualizada,
                onVerDetalle = onVerDetalle
            )
            return@Column
        }

        Column {
            Text("Combustible", style = MaterialTheme.typography.labelLarge)
            SelectorCombustible(combustible) { combustible = it }
        }

        Button(
            onClick = {
                enfoque.clearFocus()
                mostrarResultado = true
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Actualizar recomendación") }

        if (mostrarResultado) {
            val recomendacion = obtenerRecomendacion(
                lista = listaGasolineras,
                evaluaciones = listaEvaluaciones,
                reportes = listaReportes,
                criterio = criterio,
                combustible = combustible,
                litros = 0.0,
                rendimiento = 0.0,
                latUsuario = ubicacionUsuario?.latitud,
                lonUsuario = ubicacionUsuario?.longitud,
                radioBusquedaKm = preferencias.radioBusquedaKm
            )
            if (recomendacion == null) {
                val sinResultadosCerca = ubicacionUsuario != null && criterio in listOf("Menor distancia", "Menor precio")
                Text(
                    if (sinResultadosCerca) {
                        "No hay estaciones con precio de $combustible dentro del radio configurado. " +
                            "Puedes cambiarlo en Perfiles y vehículos."
                    } else when (criterio) {
                        "Menor distancia" -> "Activa tu ubicación GPS o registra coordenadas para calcular la más cercana."
                        "Mejor atención" -> "No hay evaluaciones para estaciones activas con $combustible."
                        "Menor espera" -> "No hay reportes recientes para estaciones activas con $combustible."
                        else -> "No hay precios de $combustible para estaciones activas. Descarga precios en Gasolineras."
                    }
                )
            } else {
                val principal = recomendacion.gasolineras.first()
                val distPrincipal = distanciaEstacionKm(
                    principal,
                    ubicacionUsuario?.latitud,
                    ubicacionUsuario?.longitud
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        InsigniaOrigenEstacion(principal)
                        Text(
                            if (recomendacion.gasolineras.size == 1) "Estación recomendada"
                            else "Mejor opción (${recomendacion.gasolineras.size} empatadas)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(principal.nombre, style = MaterialTheme.typography.titleLarge)
                        Text(recomendacion.explicacion, style = MaterialTheme.typography.bodyMedium)
                        PreciosEstacion(principal, combustibleDestacado = combustible)
                        TiempoPersonalEstacion(resumenesVisitas[principal.id])

                        ResumenTrasladoVehiculo(
                            gasolinera = principal,
                            distanciaKm = distPrincipal,
                            vehiculoActivo = vehiculoActivo,
                            combustiblePreferido = combustible
                        )

                        FotoEstacionVista(fotoUri = principal.fotoUri, altura = 160.dp)

                        BotonPlaticarConductor(
                            hablandoEstaEstacion = estacionHablandoId == principal.id,
                            onClick = { onPlaticarEstacion(principal) },
                            textoEscuchar = "Escuchar recomendación en voz alta",
                            modifier = Modifier.fillMaxWidth()
                        )

                        BotonComenzarRecorrido(
                            gasolinera = principal,
                            usuarioID = preferencias.usuarioID,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedButton(
                            onClick = { onVerDetalle(principal) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ver detalle completo")
                        }
                    }
                }
            }
        }
    }
}

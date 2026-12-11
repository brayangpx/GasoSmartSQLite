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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.CoordenadaUsuario
import com.example.gazosmart.abrirRutaGoogleMaps
import com.example.gazosmart.distanciaEstacionKm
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
fun PantallaRecomendaciones(
    listaGasolineras: List<Gasolinera>,
    listaEvaluaciones: List<EvaluacionServicio>,
    listaReportes: List<ReporteSaturacion>,
    preferencias: PreferenciasUsuario = PreferenciasUsuario(),
    vehiculoActivo: Vehiculo? = null,
    ubicacionUsuario: CoordenadaUsuario? = null,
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
    var combustible by rememberSaveable(preferencias.combustibleHabitual) {
        mutableStateOf(preferencias.combustibleHabitual)
    }
    var litros by rememberSaveable { mutableStateOf("20") }
    var rendimiento by rememberSaveable(vehiculoActivo?.id, vehiculoActivo?.rendimientoKmPorLitro) {
        mutableStateOf(vehiculoActivo?.rendimientoKmPorLitro?.toString() ?: "")
    }
    var mostrarResultado by rememberSaveable { mutableStateOf(true) }
    var buscandoGps by remember { mutableStateOf(false) }

    val enfoque = LocalFocusManager.current
    val compararDesvios = criterio == "Menor costo total"
    val cantidadLitros = litros.replace(',', '.').toDoubleOrNull() ?: 0.0
    val kilometrosPorLitro = rendimiento.replace(',', '.').toDoubleOrNull() ?: 0.0
    val errorLitros = mostrarResultado && compararDesvios &&
        (!cantidadLitros.isFinite() || cantidadLitros <= 0)
    val errorRendimiento = mostrarResultado && compararDesvios &&
        (!kilometrosPorLitro.isFinite() || kilometrosPorLitro <= 0)

    val opciones = listOf(
        "Menor precio" to "Menor precio",
        "Menor distancia" to "Menor distancia",
        "Menor costo total" to "Carga + traslado",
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
        Card(modifier = Modifier.fillMaxWidth()) {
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
            Text(
                when (criterio) {
                    "Menor distancia" -> "Recomienda la gasolinera más cercana a tu ubicación con el combustible elegido."
                    "Menor costo total" -> "Suma el costo de la carga y el combustible gastado en ir y volver."
                    "Mejor atención" -> "Usa las evaluaciones guardadas en este teléfono."
                    "Menor espera" -> "Usa los reportes recientes de espera guardados en este teléfono."
                    else -> "Busca el precio más bajo dentro de tu zona cercana (${preferencias.radioBusquedaKm.toInt()} km)."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Column {
            Text("Combustible", style = MaterialTheme.typography.labelLarge)
            SelectorCombustible(combustible) { combustible = it }
        }

        if (compararDesvios) {
            OutlinedTextField(
                value = litros,
                onValueChange = { litros = it },
                label = { Text("Litros a cargar") },
                singleLine = true,
                isError = errorLitros,
                supportingText = if (errorLitros) {
                    { Text("Ingresa una cantidad mayor que cero.") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rendimiento,
                onValueChange = { rendimiento = it },
                label = { Text("Rendimiento (km/L)") },
                singleLine = true,
                isError = errorRendimiento,
                supportingText = {
                    Text(
                        if (errorRendimiento) "Ingresa un rendimiento mayor que cero."
                        else if (vehiculoActivo != null) "Cargado de tu vehículo activo (${vehiculoActivo.nombre})."
                        else "Cuántos kilómetros recorre tu auto con un litro."
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = {
                enfoque.clearFocus()
                mostrarResultado = true
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Actualizar recomendación") }

        if (mostrarResultado && !errorLitros && !errorRendimiento) {
            val recomendacion = obtenerRecomendacion(
                lista = listaGasolineras,
                evaluaciones = listaEvaluaciones,
                reportes = listaReportes,
                criterio = criterio,
                combustible = combustible,
                litros = cantidadLitros,
                rendimiento = kilometrosPorLitro,
                latUsuario = ubicacionUsuario?.latitud,
                lonUsuario = ubicacionUsuario?.longitud,
                radioBusquedaKm = preferencias.radioBusquedaKm
            )
            if (recomendacion == null) {
                Text(
                    when (criterio) {
                        "Menor distancia" -> "Activa tu ubicación GPS o registra coordenadas para calcular la más cercana."
                        "Menor costo total" -> "Activa tu GPS o registra un desvío y vehículo activo para comparar el costo total."
                        "Mejor atención" -> "No hay evaluaciones para estaciones activas con $combustible."
                        "Menor espera" -> "No hay reportes recientes para estaciones activas con $combustible."
                        else -> "No hay precios de $combustible para estaciones activas. Descarga precios en el Catálogo."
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

                        BotonIrGoogleMaps(
                            onClick = { abrirRutaGoogleMaps(contexto, principal) },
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

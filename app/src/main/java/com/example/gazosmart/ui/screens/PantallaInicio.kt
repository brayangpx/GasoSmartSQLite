package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.EstadisticasPrecios
import com.example.gazosmart.combustiblesDisponibles
import com.example.gazosmart.duracionRegistradaMs
import com.example.gazosmart.estadisticasPrecios
import com.example.gazosmart.formatoTiempoEstacion
import com.example.gazosmart.mejorEvaluadas
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.model.VisitaGasolinera
import com.example.gazosmart.validarLitrosHabituales
import java.text.NumberFormat

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaInicio(
    listaGasolineras: List<Gasolinera>,
    listaEvaluaciones: List<EvaluacionServicio>,
    combustibleActual: String,
    vehiculoActivo: Vehiculo? = null,
    aliasPerfil: String,
    estacionDeVisita: Gasolinera?,
    onVerVisita: (Gasolinera) -> Unit,
    ultimaVisita: VisitaGasolinera? = null,
    destinoActivo: DestinoViaje? = null,
    onQuitarDestino: () -> Unit = {},
    guardando: Boolean = false,
    onAbrirBusquedaRapida: () -> Unit = {},
    actualizandoPrecios: Boolean,
    mensajeActualizacion: String?,
    onDescargarPrecios: () -> Unit,
    onIr: (String) -> Unit
) {
    val activas = remember(listaGasolineras) { listaGasolineras.count { it.activa } }
    val porCombustible = remember(listaGasolineras) {
        combustiblesDisponibles.associateWith { estadisticasPrecios(listaGasolineras, it) }
    }
    val hayEstadisticas = porCombustible.values.any { it != null }
    val mejores = remember(listaGasolineras, listaEvaluaciones) {
        mejorEvaluadas(listaGasolineras, listaEvaluaciones)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (estacionDeVisita != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Visita en curso", style = MaterialTheme.typography.titleMedium)
                    Text(estacionDeVisita.nombre)
                    TextButton(onClick = { onVerVisita(estacionDeVisita) }) { Text("Ver cronómetro") }
                }
            }
        }

        val catalogoVacio = listaGasolineras.isEmpty()
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (catalogoVacio) "Descarga los precios oficiales para empezar a buscar cerca de ti."
                    else "También puedes agitar el teléfono para abrir la búsqueda rápida.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = if (catalogoVacio) onDescargarPrecios else onAbrirBusquedaRapida,
                    enabled = !catalogoVacio || !actualizandoPrecios,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!catalogoVacio) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    }
                    Text(
                        when {
                            !catalogoVacio -> "Buscar gasolinera"
                            actualizandoPrecios -> "Descargando precios…"
                            else -> "Descargar precios"
                        }
                    )
                }
                if (catalogoVacio && actualizandoPrecios) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (catalogoVacio && mensajeActualizacion != null) {
                    Text(mensajeActualizacion, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        val litros = vehiculoActivo?.litrosHabituales?.takeIf(::validarLitrosHabituales)
        val numero = remember { NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 } }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Viaje actual", style = MaterialTheme.typography.titleMedium)
                Text("$aliasPerfil · $combustibleActual" + (vehiculoActivo?.let { " · ${it.nombre}" } ?: ""))
                if (vehiculoActivo != null && litros != null) {
                    Text("${numero.format(vehiculoActivo.rendimientoKmPorLitro)} km/L · ${numero.format(litros)} L por carga")
                } else if (!catalogoVacio) {
                    Text("Configura un vehículo y sus litros habituales para estimar carga y traslado.")
                }
                Text("Destino: ${destinoActivo?.nombre ?: "Sin destino"}")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (litros == null && !catalogoVacio) {
                        OutlinedButton(onClick = { onIr("configurar-vehiculo") }) { Text("Configurar vehículo") }
                    } else {
                        TextButton(onClick = { onIr("configuracion") }) { Text("Perfil y vehículo") }
                    }
                    TextButton(onClick = { onIr("destinos") }) {
                        Text(if (destinoActivo == null) "Elegir destino" else "Cambiar destino")
                    }
                    if (destinoActivo != null) {
                        TextButton(onClick = onQuitarDestino, enabled = !guardando) { Text("Quitar destino") }
                    }
                }
            }
        }

        val duracionUltima = ultimaVisita?.duracionRegistradaMs
        if (ultimaVisita != null && duracionUltima != null) {
            val estacion = remember(listaGasolineras, ultimaVisita.gasolineraID) {
                listaGasolineras.firstOrNull { it.id == ultimaVisita.gasolineraID }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Última visita", style = MaterialTheme.typography.titleMedium)
                    estacion?.let { Text(it.nombre) }
                    Text("${formatoTiempoEstacion(duracionUltima)} en la estación")
                    TextButton(onClick = { onIr("visitas") }) { Text("Mis visitas") }
                }
            }
        } else {
            TextButton(onClick = { onIr("visitas") }) { Text("Mis visitas") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onIr("catalogo") }, modifier = Modifier.fillMaxWidth()) {
                Text("Gasolineras")
            }
            OutlinedButton(onClick = { onIr("comparador") }, modifier = Modifier.fillMaxWidth()) {
                Text("Comparar precios por litro")
            }
            TextButton(onClick = { onIr("registrar") }) { Text("Registrar gasolinera") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Panel estadístico", style = MaterialTheme.typography.titleLarge)
            Text(
                "${listaGasolineras.size} estaciones guardadas · $activas activas en el catálogo",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                if (hayEstadisticas) "Precios disponibles de las estaciones activas."
                else "Los precios aparecerán al descargar o registrar gasolineras.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (hayEstadisticas) {
            for ((combustible, datos) in porCombustible) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val tituloComb = if (combustible == combustibleActual) {
                            "$combustible (en uso)"
                        } else {
                            combustible
                        }
                        Text(tituloComb, style = MaterialTheme.typography.titleMedium)
                        if (datos == null) {
                            Text("Sin precios disponibles", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            ResumenPrecios(datos)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Mejor servicio evaluado", style = MaterialTheme.typography.titleMedium)
            if (mejores.isEmpty()) {
                Text("Sin evaluaciones")
            } else {
                for (gasolinera in mejores) {
                    Text(gasolinera.nombre)
                }
            }
        }
    }
}

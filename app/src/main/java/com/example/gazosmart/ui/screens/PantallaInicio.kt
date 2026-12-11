package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.EstadisticasPrecios
import com.example.gazosmart.estadisticasPrecios
import com.example.gazosmart.mejorEvaluadas
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.Vehiculo

@Composable
fun PantallaInicio(
    listaGasolineras: List<Gasolinera>,
    listaEvaluaciones: List<EvaluacionServicio>,
    preferencias: PreferenciasUsuario = PreferenciasUsuario(),
    vehiculoActivo: Vehiculo? = null,
    aliasPerfil: String,
    estacionDeVisita: Gasolinera?,
    onVerVisita: (Gasolinera) -> Unit,
    onAbrirBusquedaRapida: () -> Unit = {},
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

        // Tarjeta destacada: Búsqueda rápida por sensor de movimiento (agitar el teléfono)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Vibration,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Agita tu teléfono para búsqueda rápida",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    "Con un solo toque elige Menor precio o Menor distancia: GazoSmart te platicará la estación recomendada y abrirá la ruta en Google Maps.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "Seguridad vial: úsalo con el vehículo detenido o con ayuda de un acompañante.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Button(
                    onClick = onAbrirBusquedaRapida,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Vibration, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Abrir búsqueda rápida ahora")
                }
            }
        }

        // Resumen amigable de perfil actual (combustible + vehículo activo)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(aliasPerfil, style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Combustible habitual: ${preferencias.combustibleHabitual} · Prioridad: ${preferencias.prioridadBusqueda}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    if (vehiculoActivo != null) {
                        "Vehículo activo: ${vehiculoActivo.nombre} (${vehiculoActivo.tipo} · ${vehiculoActivo.rendimientoKmPorLitro} km/L)"
                    } else {
                        "Sin vehículo activo configurado todavía."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { onIr("configuracion") }) {
                    Text("Perfiles y vehículos")
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onIr("catalogo") }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text("Catálogo y descarga de API CNE")
            }
            OutlinedButton(onClick = { onIr("comparador") }, modifier = Modifier.fillMaxWidth()) {
                Text("Comparar precios por litro")
            }
            TextButton(onClick = { onIr("registrar") }) { Text("Registrar gasolinera manual (con foto)") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Panel estadístico", style = MaterialTheme.typography.titleLarge)
            Text(
                "${listaGasolineras.size} estaciones guardadas · $activas activas en el catálogo",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                if (hayEstadisticas) "Precios disponibles de las estaciones activas."
                else "En Catálogo puedes descargar precios oficiales de la CNE o agregar una estación manualmente.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (hayEstadisticas) {
            for ((combustible, datos) in porCombustible) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val tituloComb = if (combustible == preferencias.combustibleHabitual) {
                            "$combustible (tu habitual)"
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

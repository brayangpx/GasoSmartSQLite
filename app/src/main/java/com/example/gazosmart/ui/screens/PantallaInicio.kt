package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.EstadisticasPrecios
import com.example.gazosmart.estadisticasPrecios
import com.example.gazosmart.mejorEvaluadas
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera

@Composable
fun PantallaInicio(
    listaGasolineras: List<Gasolinera>,
    listaEvaluaciones: List<EvaluacionServicio>,
    onIr: (String) -> Unit
) {
    val activas = remember(listaGasolineras) { listaGasolineras.count { it.activa } }
    val porCombustible = remember(listaGasolineras) {
        val estadisticas = mutableMapOf<String, EstadisticasPrecios?>()
        for (combustible in combustiblesDisponibles) {
            estadisticas[combustible] = estadisticasPrecios(listaGasolineras, combustible)
        }
        estadisticas
    }
    val hayEstadisticas = porCombustible.values.any { it != null }
    val mejores = remember(listaGasolineras, listaEvaluaciones) {
        mejorEvaluadas(listaGasolineras, listaEvaluaciones)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onIr("catalogo") }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text("Buscar gasolinera")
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
                else "En Buscar gasolinera puedes descargar precios o agregar una estación manualmente.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (hayEstadisticas) {
            for ((combustible, datos) in porCombustible) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(combustible, style = MaterialTheme.typography.titleMedium)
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

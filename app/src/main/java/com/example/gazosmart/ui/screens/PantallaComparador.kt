package com.example.gazosmart.ui.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.gazosmart.estadisticasPrecios
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.precioCombustible
import com.example.gazosmart.semaforoPrecio

@Composable
fun PantallaComparador(listaGasolineras: List<Gasolinera>) {
    var combustible by rememberSaveable { mutableStateOf("Regular") }
    var soloExtremos by rememberSaveable { mutableStateOf(false) }
    val oscuro = isSystemInDarkTheme()
    val estadisticas = remember(listaGasolineras, combustible) {
        estadisticasPrecios(listaGasolineras, combustible)
    }
    val ordenadas = remember(listaGasolineras, combustible) {
        val estacionesConPrecio = mutableListOf<Pair<Gasolinera, Double>>()
        for (gasolinera in listaGasolineras) {
            val precio = precioCombustible(gasolinera, combustible)
            if (gasolinera.activa && precio != null) {
                estacionesConPrecio.add(Pair(gasolinera, precio))
            }
        }
        estacionesConPrecio.sortBy { it.second }
        estacionesConPrecio
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "combustible") {
            Column {
                Text("Combustible", style = MaterialTheme.typography.labelLarge)
                SelectorCombustible(combustible) { combustible = it }
            }
        }
        if (estadisticas == null) {
            item { Text("Sin precios disponibles para $combustible en estaciones activas.") }
        } else {
            item(key = "resumen") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Precios del catálogo", style = MaterialTheme.typography.titleMedium)
                        ResumenPrecios(estadisticas)
                    }
                }
            }
            item(key = "ranking") {
                Column {
                    Text("De menor a mayor precio", style = MaterialTheme.typography.titleMedium)
                    FilterChip(
                        selected = soloExtremos,
                        onClick = { soloExtremos = !soloExtremos },
                        label = { Text("Solo mínimo y máximo") }
                    )
                }
            }
            val visibles = if (soloExtremos) {
                val extremos = mutableListOf<Pair<Gasolinera, Double>>()
                for (entrada in ordenadas) {
                    val precio = entrada.second
                    if (precio == estadisticas.minimo || precio == estadisticas.maximo) {
                        extremos.add(entrada)
                    }
                }
                extremos
            } else {
                ordenadas
            }
            items(visibles, key = { it.first.id }) { (gasolinera, precio) ->
                val extremo = when {
                    precio == estadisticas.minimo && precio == estadisticas.maximo -> "Mínimo y máximo"
                    precio == estadisticas.minimo -> "Precio mínimo"
                    precio == estadisticas.maximo -> "Precio máximo"
                    else -> null
                }
                val clasificacion = semaforoPrecio(precio, estadisticas.promedio)
                val color = when (clasificacion) {
                    "Por debajo del promedio" -> if (oscuro) Color(0xFF9AD7A0) else Color(0xFF24612B)
                    "Por encima del promedio" -> MaterialTheme.colorScheme.error
                    else -> if (oscuro) Color(0xFFE7C86B) else Color(0xFF755900)
                }
                val origen = origenPrecio(gasolinera)
                val permiso = gasolinera.permiso
                val referencia = if (permiso == null) origen else "$origen · $permiso"
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(gasolinera.nombre, style = MaterialTheme.typography.titleMedium)
                        Text("${importeMxn(precio)} MXN/L", style = MaterialTheme.typography.headlineSmall)
                        if (extremo != null) {
                            Text(extremo, style = MaterialTheme.typography.labelLarge)
                        }
                        Text(clasificacion, color = color, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            referencia,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

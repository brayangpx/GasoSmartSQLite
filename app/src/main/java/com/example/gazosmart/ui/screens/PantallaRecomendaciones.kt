package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.obtenerRecomendacion

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaRecomendaciones(
    listaGasolineras: List<Gasolinera>,
    listaEvaluaciones: List<EvaluacionServicio>,
    listaReportes: List<ReporteSaturacion>
) {
    var criterio by rememberSaveable { mutableStateOf("Menor precio") }
    var combustible by rememberSaveable { mutableStateOf("Regular") }
    var litros by rememberSaveable { mutableStateOf("") }
    var rendimiento by rememberSaveable { mutableStateOf("") }
    var mostrarResultado by rememberSaveable { mutableStateOf(false) }
    val enfoque = LocalFocusManager.current
    val compararDesvios = criterio == "Menor costo total"
    val cantidadLitros = litros.toDoubleOrNull() ?: 0.0
    val kilometrosPorLitro = rendimiento.toDoubleOrNull() ?: 0.0
    val errorLitros = mostrarResultado && compararDesvios &&
        (!cantidadLitros.isFinite() || cantidadLitros <= 0)
    val errorRendimiento = mostrarResultado && compararDesvios &&
        (!kilometrosPorLitro.isFinite() || kilometrosPorLitro <= 0)
    val opciones = listOf(
        "Menor precio" to "Precio por litro",
        "Menor costo total" to "Carga + desvío",
        "Mejor atención" to "Mejor atención",
        "Menor espera" to "Menor espera"
    )

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("¿Qué quieres priorizar?", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((opcion, texto) in opciones) {
                    FilterChip(selected = criterio == opcion, label = { Text(texto) }, onClick = {
                        criterio = opcion
                        mostrarResultado = false
                    })
                }
            }
            Text(
                when (criterio) {
                    "Menor costo total" -> "Suma la carga y el combustible del desvío. Usa desvíos de un mismo trayecto."
                    "Mejor atención" -> "Usa las evaluaciones guardadas en este teléfono."
                    "Menor espera" -> "Usa los reportes recientes de espera guardados en este teléfono."
                    else -> "Busca el precio más bajo del combustible que elijas."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Column {
            Text("Combustible", style = MaterialTheme.typography.labelLarge)
            SelectorCombustible(combustible) {
                combustible = it
                mostrarResultado = false
            }
        }
        if (compararDesvios) {
            OutlinedTextField(
                value = litros,
                onValueChange = {
                    litros = it
                    mostrarResultado = false
                },
                label = { Text("Litros a cargar") },
                singleLine = true,
                isError = errorLitros,
                supportingText = if (errorLitros) { { Text("Ingresa una cantidad mayor que cero.") } } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rendimiento,
                onValueChange = {
                    rendimiento = it
                    mostrarResultado = false
                },
                label = { Text("Rendimiento (km/L)") },
                singleLine = true,
                isError = errorRendimiento,
                supportingText = {
                    Text(if (errorRendimiento) "Ingresa un rendimiento mayor que cero."
                        else "Cuántos kilómetros recorre tu auto con un litro.")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Button(onClick = {
            enfoque.clearFocus()
            mostrarResultado = true
        }, modifier = Modifier.fillMaxWidth()) { Text("Ver recomendación") }

        if (mostrarResultado && !errorLitros && !errorRendimiento) {
            val recomendacion = obtenerRecomendacion(
                listaGasolineras, listaEvaluaciones, listaReportes, criterio, combustible,
                cantidadLitros, kilometrosPorLitro
            )
            if (recomendacion == null) {
                Text(
                    when (criterio) {
                        "Menor costo total" -> "No hay estaciones activas con $combustible y un desvío registrado. Puedes agregarlo en Editar gasolinera."
                        "Mejor atención" -> "No hay evaluaciones para estaciones activas con $combustible."
                        "Menor espera" -> "No hay reportes recientes para estaciones activas con $combustible."
                        else -> "No hay precios de $combustible para estaciones activas."
                    }
                )
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (recomendacion.gasolineras.size == 1) "Estación recomendada" else "Estaciones empatadas",
                            style = MaterialTheme.typography.titleMedium
                        )
                        for (gasolinera in recomendacion.gasolineras) {
                            Text(gasolinera.nombre, style = MaterialTheme.typography.bodyLarge)
                        }
                        Text(recomendacion.explicacion, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

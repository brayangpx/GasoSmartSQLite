package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.obtenerRecomendacion

@Composable
fun PantallaRecomendaciones(
    listaGasolineras: Array<Gasolinera?>,
    totalGasolineras: Int,
    listaEvaluaciones: Array<EvaluacionServicio?>,
    totalEvaluaciones: Int,
    listaReportes: Array<ReporteSaturacion?>,
    totalReportes: Int,
    versionDatos: Int
) {
    var criterio by remember { mutableStateOf("Menor precio") }
    var combustible by remember { mutableStateOf("Regular") }
    var menuCriterio by remember { mutableStateOf(false) }
    var menuCombustible by remember { mutableStateOf(false) }
    var litros by remember { mutableStateOf("") }
    var rendimiento by remember { mutableStateOf("") }
    var mostrarResultado by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Recomendaciones")
        Box {
            Button(onClick = { menuCriterio = true }) { Text("Criterio: $criterio") }
            DropdownMenu(expanded = menuCriterio, onDismissRequest = { menuCriterio = false }) {
                for (opcion in listOf("Menor precio", "Menor costo total", "Mejor atención", "Menor espera")) {
                    DropdownMenuItem(text = { Text(opcion) }, onClick = {
                        criterio = opcion
                        menuCriterio = false
                        mostrarResultado = false
                    })
                }
            }
        }
        Box {
            Button(onClick = { menuCombustible = true }) { Text("Combustible: $combustible") }
            DropdownMenu(expanded = menuCombustible, onDismissRequest = { menuCombustible = false }) {
                for (opcion in listOf("Regular", "Premium", "Diésel")) {
                    DropdownMenuItem(text = { Text(opcion) }, onClick = {
                        combustible = opcion
                        menuCombustible = false
                        mostrarResultado = false
                    })
                }
            }
        }
        if (criterio == "Menor costo total") {
            OutlinedTextField(
                value = litros, onValueChange = { litros = it; mostrarResultado = false },
                label = { Text("Litros") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rendimiento, onValueChange = { rendimiento = it; mostrarResultado = false },
                label = { Text("Rendimiento (km/L)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Button(onClick = {
            if (criterio == "Menor costo total" &&
                ((litros.toDoubleOrNull() ?: 0.0) <= 0 || (rendimiento.toDoubleOrNull() ?: 0.0) <= 0)
            ) {
                error = "Ingresa litros y rendimiento mayores que cero"
                mostrarResultado = false
            } else {
                error = ""
                mostrarResultado = true
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Obtener recomendación") }

        if (error.isNotEmpty()) Text(error)
        if (mostrarResultado) {
            val recomendacion = obtenerRecomendacion(
                listaGasolineras, totalGasolineras, listaEvaluaciones, totalEvaluaciones,
                listaReportes, totalReportes, criterio, combustible,
                litros.toDoubleOrNull() ?: 0.0, rendimiento.toDoubleOrNull() ?: 0.0
            )
            if (recomendacion == null) {
                Text("No hay datos suficientes para recomendar una gasolinera")
            } else {
                Text("Estación(es) recomendada(s): ${recomendacion.gasolineras.joinToString { it.nombre }}")
                Text(recomendacion.explicacion)
            }
        }
        Text("Solo se consideran estaciones activas con el combustible seleccionado.")
        Text("Son resultados calculados con datos de prueba u observaciones del usuario, no información oficial.")
    }
}
package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
        listOf("Regular", "Premium", "Diésel").associateWith { estadisticasPrecios(listaGasolineras, it) }
    }
    val mejores = remember(listaGasolineras, listaEvaluaciones) {
        mejorEvaluadas(listaGasolineras, listaEvaluaciones)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("GAZOSMART - Panel estadístico")
        Text("Gasolineras registradas: ${listaGasolineras.size}")
        Text("Gasolineras activas: $activas")

        for ((combustible, datos) in porCombustible) {
            Text("Precios de $combustible (estaciones activas)")
            if (datos == null) {
                Text("Sin datos")
            } else {
                Text("Mínimo: $${"%.2f".format(datos.minimo)} MXN/L")
                Text("Máximo: $${"%.2f".format(datos.maximo)} MXN/L")
                Text("Promedio: $${"%.2f".format(datos.promedio)} MXN/L")
            }
        }

        if (mejores.isEmpty()) {
            Text("Mejor evaluada: Sin evaluaciones")
        } else {
            Text("Mejor evaluada: ${mejores.joinToString { it.nombre }}")
        }

        Text("Accesos rápidos")
        Button(onClick = { onIr("catalogo") }, modifier = Modifier.fillMaxWidth()) {
            Text("Catálogo")
        }
        Button(onClick = { onIr("registrar") }, modifier = Modifier.fillMaxWidth()) {
            Text("Registrar gasolinera")
        }
        Button(onClick = { onIr("comparador") }, modifier = Modifier.fillMaxWidth()) {
            Text("Comparador de precios")
        }

        Text("Los precios guardados se pueden consultar sin conexión. Actualízalos desde el catálogo.")
    }
}

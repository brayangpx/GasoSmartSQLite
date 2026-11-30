package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.estadisticasPrecios
import com.example.gazosmart.mejorEvaluadas
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera

@Composable
fun PantallaInicio(
    listaGasolineras: Array<Gasolinera?>,
    totalGasolineras: Int,
    listaEvaluaciones: Array<EvaluacionServicio?>,
    totalEvaluaciones: Int,
    versionDatos: Int,
    onIr: (String) -> Unit
) {
    var activas = 0
    for (i in 0 until totalGasolineras) {
        if (listaGasolineras[i]?.activa == true) activas++
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("GAZOSMART - Panel estadístico")
        Text("Gasolineras registradas: $totalGasolineras")
        Text("Gasolineras activas: $activas")

        for (combustible in listOf("Regular", "Premium", "Diésel")) {
            val datos = estadisticasPrecios(listaGasolineras, totalGasolineras, combustible)
            Text("Precios de $combustible (estaciones activas)")
            if (datos == null) {
                Text("Sin datos")
            } else {
                Text("Mínimo: $${"%.2f".format(datos.minimo)} MXN/L")
                Text("Máximo: $${"%.2f".format(datos.maximo)} MXN/L")
                Text("Promedio: $${"%.2f".format(datos.promedio)} MXN/L")
            }
        }

        val mejores = mejorEvaluadas(
            listaGasolineras, totalGasolineras, listaEvaluaciones, totalEvaluaciones
        )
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

        Text("Datos de prueba o capturados manualmente; no son oficiales ni en tiempo real.")
        Text("Los datos se guardan solo en memoria y se pierden al cerrar el proceso de la aplicación.")
    }
}
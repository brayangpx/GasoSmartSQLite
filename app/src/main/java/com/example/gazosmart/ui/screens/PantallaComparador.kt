package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.gazosmart.estadisticasPrecios
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.precioCombustible
import com.example.gazosmart.semaforoPrecio

@Composable
fun PantallaComparador(
    listaGasolineras: Array<Gasolinera?>,
    totalGasolineras: Int,
    versionDatos: Int
) {
    var combustible by remember { mutableStateOf("Regular") }
    var menuCombustible by remember { mutableStateOf(false) }

    val estadisticas = estadisticasPrecios(listaGasolineras, totalGasolineras, combustible)
    val ordenadas = mutableListOf<Gasolinera>()
    for (i in 0 until totalGasolineras) {
        val g = listaGasolineras[i]
        if (g != null && g.activa && precioCombustible(g, combustible) != null) ordenadas.add(g)
    }
    ordenadas.sortBy { precioCombustible(it, combustible) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Comparador de precios")
        Box {
            Button(onClick = { menuCombustible = true }) { Text("Combustible: $combustible") }
            DropdownMenu(expanded = menuCombustible, onDismissRequest = { menuCombustible = false }) {
                for (opcion in listOf("Regular", "Premium", "Diésel")) {
                    DropdownMenuItem(text = { Text(opcion) }, onClick = {
                        combustible = opcion
                        menuCombustible = false
                    })
                }
            }
        }

        if (estadisticas == null) {
            Text("No hay estaciones activas con ese combustible")
        } else {
            Text("Precio mínimo: $${"%.2f".format(estadisticas.minimo)} MXN/L")
            Text("Estación(es) con mínimo: ${estadisticas.masBaratas.joinToString { it.nombre }}")
            Text("Precio máximo: $${"%.2f".format(estadisticas.maximo)} MXN/L")
            Text("Estación(es) con máximo: ${estadisticas.masCaras.joinToString { it.nombre }}")
            Text("Precio promedio: $${"%.2f".format(estadisticas.promedio)} MXN/L")
            Text("Ordenadas de menor a mayor precio")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (g in ordenadas) {
                    item(key = "${g.id}-$versionDatos") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(g.nombre)
                                Text("$${"%.2f".format(precioCombustible(g, combustible))} MXN/L")
                                val precio = precioCombustible(g, combustible)
                                if (precio != null) {
                                    val clasificacion = semaforoPrecio(precio, estadisticas.promedio)
                                    val color = when (clasificacion) {
                                        "Por debajo del promedio" -> Color(0xFF2E7D32)
                                        "Por encima del promedio" -> Color(0xFFC62828)
                                        else -> Color(0xFF806000)
                                    }
                                    Text("Semáforo: $clasificacion", color = color)
                                }
                            }
                        }
                    }
                }
            }
        }
        Text("Precios capturados manualmente, no oficiales.")
    }
}
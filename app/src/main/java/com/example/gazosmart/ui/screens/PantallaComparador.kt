package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
    listaGasolineras: List<Gasolinera>
) {
    var combustible by remember { mutableStateOf("Regular") }
    var menuCombustible by remember { mutableStateOf(false) }

    val estadisticas = remember(listaGasolineras, combustible) {
        estadisticasPrecios(listaGasolineras, combustible)
    }
    val ordenadas = remember(listaGasolineras, combustible) {
        listaGasolineras.filter { it.activa }
            .mapNotNull { gasolinera ->
                precioCombustible(gasolinera, combustible)?.let { gasolinera to it }
            }.sortedBy { it.second }
    }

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
            Text("Precios guardados de la CNE y registros manuales.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ordenadas, key = { it.first.id }) { (gasolinera, precio) ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(gasolinera.nombre)
                            val origen = gasolinera.permiso?.let { "CNE · $it" } ?: "Registro manual"
                            Text(origen)
                            Text("$${"%.2f".format(precio)} MXN/L")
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

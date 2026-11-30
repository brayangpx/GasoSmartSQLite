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
import com.example.gazosmart.compararCostos
import com.example.gazosmart.costoCarga
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.precioCombustible

@Composable
fun PantallaCalculadora(
    listaGasolineras: Array<Gasolinera?>,
    totalGasolineras: Int,
    versionDatos: Int
) {
    var combustible by remember { mutableStateOf("Regular") }
    var menuCombustible by remember { mutableStateOf(false) }
    var gasolineraID by remember { mutableStateOf<Int?>(null) }
    var menuGasolineras by remember { mutableStateOf(false) }
    var litros by remember { mutableStateOf("") }
    var rendimiento by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var mostrarCarga by remember { mutableStateOf(false) }
    var mostrarComparacion by remember { mutableStateOf(false) }

    val gasolinerasDisponibles = mutableListOf<Gasolinera>()
    for (i in 0 until totalGasolineras) {
        val g = listaGasolineras[i]
        if (g != null && g.activa && precioCombustible(g, combustible) != null) {
            gasolinerasDisponibles.add(g)
        }
    }
    var seleccionada: Gasolinera? = null
    for (g in gasolinerasDisponibles) if (g.id == gasolineraID) seleccionada = g

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Calculadora de combustible y desvíos")
        Box {
            Button(onClick = { menuCombustible = true }) { Text("Combustible: $combustible") }
            DropdownMenu(expanded = menuCombustible, onDismissRequest = { menuCombustible = false }) {
                for (opcion in listOf("Regular", "Premium", "Diésel")) {
                    DropdownMenuItem(text = { Text(opcion) }, onClick = {
                        combustible = opcion
                        gasolineraID = null
                        mostrarCarga = false
                        mostrarComparacion = false
                        menuCombustible = false
                    })
                }
            }
        }
        if (gasolinerasDisponibles.isEmpty()) {
            Text("No hay estaciones activas con ese combustible")
        } else {
            Box {
                Button(onClick = { menuGasolineras = true }) {
                    Text(seleccionada?.nombre ?: "Seleccionar gasolinera")
                }
                DropdownMenu(expanded = menuGasolineras, onDismissRequest = { menuGasolineras = false }) {
                    for (g in gasolinerasDisponibles) {
                        DropdownMenuItem(text = { Text(g.nombre) }, onClick = {
                            gasolineraID = g.id
                            mostrarCarga = false
                            menuGasolineras = false
                        })
                    }
                }
            }
            OutlinedTextField(
                value = litros, onValueChange = { litros = it; mostrarCarga = false; mostrarComparacion = false },
                label = { Text("Litros") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = {
                val l = litros.toDoubleOrNull()
                if (seleccionada == null || l == null || l <= 0) {
                    error = "Selecciona una estación e ingresa litros mayores que cero"
                    mostrarCarga = false
                } else {
                    error = ""
                    mostrarCarga = true
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Calcular costo de carga") }
            if (mostrarCarga && seleccionada != null) {
                val l = litros.toDoubleOrNull()
                val precio = precioCombustible(seleccionada, combustible)
                if (l != null && l > 0 && precio != null) {
                    Text("Costo de carga: $${"%.2f".format(costoCarga(l, precio))} MXN")
                }
            }
            OutlinedTextField(
                value = rendimiento,
                onValueChange = { rendimiento = it; mostrarComparacion = false },
                label = { Text("Rendimiento del vehículo (km/L)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = {
                val l = litros.toDoubleOrNull()
                val r = rendimiento.toDoubleOrNull()
                if (l == null || l <= 0 || r == null || r <= 0) {
                    error = "Ingresa litros y rendimiento mayores que cero"
                    mostrarComparacion = false
                } else {
                    error = ""
                    mostrarComparacion = true
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Comparar costo total con desvío") }
            if (error.isNotEmpty()) Text(error)
            if (mostrarComparacion) {
                val l = litros.toDoubleOrNull()
                val r = rendimiento.toDoubleOrNull()
                if (l != null && l > 0 && r != null && r > 0) {
                    val resultados = compararCostos(listaGasolineras, totalGasolineras, combustible, l, r)
                    for (resultado in resultados) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(resultado.gasolinera.nombre)
                                Text("Carga: $${"%.2f".format(resultado.carga)} MXN")
                                Text("Desvío ida: ${resultado.gasolinera.distanciaDesvioIdaKm} km")
                                Text("Extra ida y vuelta: $${"%.2f".format(resultado.extra)} MXN")
                                Text("Costo total: $${"%.2f".format(resultado.total)} MXN")
                            }
                        }
                    }
                    Text("Ordenadas de menor a mayor costo total estimado.")
                }
            }
            Text("Supuestos: desvío de ida y vuelta, rendimiento constante y precio de la estación. No incluye desgaste, peajes ni valor del tiempo.")
        }
    }
}
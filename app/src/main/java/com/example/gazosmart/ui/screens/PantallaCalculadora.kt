package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.compararCostos
import com.example.gazosmart.costoCarga
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.precioCombustible

@Composable
fun PantallaCalculadora(
    listaGasolineras: List<Gasolinera>,
    gasolineraInicial: Gasolinera? = null
) {
    var combustible by rememberSaveable(gasolineraInicial?.id) {
        val inicial = gasolineraInicial?.let { estacion ->
            combustiblesDisponibles.firstOrNull { precioCombustible(estacion, it) != null }
        }
        mutableStateOf(inicial ?: "Regular")
    }
    var gasolineraID by rememberSaveable(gasolineraInicial?.id) { mutableStateOf(gasolineraInicial?.id) }
    var litros by rememberSaveable { mutableStateOf("") }
    var rendimiento by rememberSaveable { mutableStateOf("") }
    var mostrarCarga by rememberSaveable { mutableStateOf(false) }
    var mostrarComparacion by rememberSaveable { mutableStateOf(false) }

    val gasolinerasDisponibles = remember(listaGasolineras, combustible) {
        listaGasolineras.filter { it.activa && precioCombustible(it, combustible) != null }
    }
    val seleccionada = gasolinerasDisponibles.firstOrNull { it.id == gasolineraID }
    val precioSeleccionado = seleccionada?.let { precioCombustible(it, combustible) }
    val litrosValidos = litros.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
    val rendimientoValido = rendimiento.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
    val resultados = remember(listaGasolineras, combustible, litrosValidos, rendimientoValido, mostrarComparacion) {
        if (mostrarComparacion && litrosValidos != null && rendimientoValido != null) {
            compararCostos(listaGasolineras, combustible, litrosValidos, rendimientoValido)
        } else {
            emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "carga") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Costo de carga", style = MaterialTheme.typography.titleLarge)
                SelectorCombustible(combustible) { opcion ->
                    if (combustible != opcion) {
                        combustible = opcion
                        mostrarCarga = false
                        mostrarComparacion = false
                    }
                }

                if (gasolinerasDisponibles.isEmpty()) {
                    Text("No hay estaciones activas con precios de $combustible.")
                } else {
                    SelectorGasolinera(gasolinerasDisponibles, seleccionada) {
                        gasolineraID = it.id
                        mostrarCarga = false
                    }
                    if (precioSeleccionado != null) {
                        Text(
                            "Precio guardado: ${importeMxn(precioSeleccionado)} MXN/L",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    OutlinedTextField(
                        value = litros,
                        onValueChange = {
                            litros = it
                            mostrarCarga = false
                            mostrarComparacion = false
                        },
                        label = { Text("Litros") },
                        isError = (mostrarCarga || mostrarComparacion) && litrosValidos == null,
                        supportingText = if ((mostrarCarga || mostrarComparacion) && litrosValidos == null) {
                            { Text("Ingresa una cantidad mayor que cero.") }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { mostrarCarga = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Calcular costo de carga") }
                    if (mostrarCarga && precioSeleccionado == null) {
                        Text("Selecciona una gasolinera.", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (mostrarCarga && precioSeleccionado != null && litrosValidos != null) {
            item(key = "resultado-carga") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Carga estimada", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "${importeMxn(costoCarga(litrosValidos, precioSeleccionado))} MXN",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            "$litrosValidos L × ${importeMxn(precioSeleccionado)} MXN/L",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        if (gasolinerasDisponibles.isNotEmpty()) {
            item(key = "comparar") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Costo con desvío", style = MaterialTheme.typography.titleLarge)
                    Text("Compara estaciones con desvío registrado. Puedes agregarlo al editar una estación.")
                    OutlinedTextField(
                        value = rendimiento,
                        onValueChange = { rendimiento = it; mostrarComparacion = false },
                        label = { Text("Rendimiento (km/L)") },
                        isError = mostrarComparacion && rendimientoValido == null,
                        supportingText = if (mostrarComparacion && rendimientoValido == null) {
                            { Text("Ingresa un rendimiento mayor que cero.") }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { mostrarComparacion = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Comparar costo total") }
                    if (mostrarComparacion && litrosValidos == null) {
                        Text(
                            "Ingresa los litros en Costo de carga.",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (mostrarComparacion && litrosValidos != null && rendimientoValido != null) {
                item(key = "orden") {
                    Text(
                        if (resultados.isEmpty()) "No hay estaciones con desvío registrado para $combustible."
                        else "De menor a mayor costo total estimado",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(resultados, key = { it.gasolinera.id }) { resultado ->
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(resultado.gasolinera.nombre, style = MaterialTheme.typography.titleMedium)
                            Text("Total estimado", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "${importeMxn(resultado.total)} MXN",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text("Carga: ${importeMxn(resultado.carga)} MXN")
                            Text(
                                "Desvío ida y vuelta: ${importeMxn(resultado.extra)} MXN " +
                                    "(${resultado.gasolinera.distanciaDesvioIdaKm} km de ida)"
                            )
                        }
                    }
                }
            }
            item(key = "supuestos") {
                Text(
                    "La estimación utiliza un rendimiento constante y el precio de la estación. " +
                        "Excluye desgaste, peajes y valor del tiempo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

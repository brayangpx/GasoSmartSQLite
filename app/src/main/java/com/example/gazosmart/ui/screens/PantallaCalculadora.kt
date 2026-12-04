package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.compararCostos
import com.example.gazosmart.costoCarga
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.precioCombustible

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaCalculadora(
    listaGasolineras: List<Gasolinera>,
    gasolineraInicial: Gasolinera? = null
) {
    var combustible by rememberSaveable(gasolineraInicial?.id) {
        var combustibleInicial = "Regular"
        if (gasolineraInicial != null) {
            for (opcion in combustiblesDisponibles) {
                if (precioCombustible(gasolineraInicial, opcion) != null) {
                    combustibleInicial = opcion
                    break
                }
            }
        }
        mutableStateOf(combustibleInicial)
    }
    var gasolineraID by rememberSaveable(gasolineraInicial?.id) { mutableStateOf(gasolineraInicial?.id) }
    var litros by rememberSaveable { mutableStateOf("") }
    var rendimiento by rememberSaveable { mutableStateOf("") }
    var mostrarCarga by rememberSaveable { mutableStateOf(false) }
    var mostrarComparacion by rememberSaveable { mutableStateOf(false) }
    var compararDesvios by rememberSaveable { mutableStateOf(false) }
    val enfoque = LocalFocusManager.current

    val gasolinerasDisponibles = remember(listaGasolineras, combustible) {
        val estacionesConCombustible = mutableListOf<Gasolinera>()
        for (gasolinera in listaGasolineras) {
            if (gasolinera.activa && precioCombustible(gasolinera, combustible) != null) {
                estacionesConCombustible.add(gasolinera)
            }
        }
        estacionesConCombustible
    }
    val seleccionada = gasolinerasDisponibles.firstOrNull { gasolinera ->
        gasolinera.id == gasolineraID
    }
    val precioSeleccionado = if (seleccionada == null) null else precioCombustible(seleccionada, combustible)

    val cantidadLitros = litros.toDoubleOrNull()
    val litrosValidos = if (cantidadLitros != null && cantidadLitros.isFinite() && cantidadLitros > 0) {
        cantidadLitros
    } else {
        null
    }
    val kilometrosPorLitro = rendimiento.toDoubleOrNull()
    val rendimientoValido = if (kilometrosPorLitro != null &&
        kilometrosPorLitro.isFinite() && kilometrosPorLitro > 0
    ) {
        kilometrosPorLitro
    } else {
        null
    }
    val seIntentoCalcular = if (compararDesvios) mostrarComparacion else mostrarCarga
    val errorLitros = seIntentoCalcular && litrosValidos == null
    val errorRendimiento = mostrarComparacion && rendimientoValido == null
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
        item(key = "formulario") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !compararDesvios,
                        onClick = { compararDesvios = false },
                        label = { Text("Una carga") }
                    )
                    FilterChip(
                        selected = compararDesvios,
                        onClick = { compararDesvios = true },
                        label = { Text("Carga + desvío") }
                    )
                }
                Text(
                    if (compararDesvios) "Compara lo que pagarías por cargar y desviarte."
                    else "Calcula cuánto pagarías por cargar en una estación.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("Combustible", style = MaterialTheme.typography.labelLarge)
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
                    if (!compararDesvios) {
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
                    }
                    OutlinedTextField(
                        value = litros,
                        onValueChange = {
                            litros = it
                            mostrarCarga = false
                            mostrarComparacion = false
                        },
                        label = { Text("Litros a cargar") },
                        isError = errorLitros,
                        supportingText = if (errorLitros) {
                            { Text("Ingresa una cantidad mayor que cero.") }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (compararDesvios) {
                        OutlinedTextField(
                            value = rendimiento,
                            onValueChange = {
                                rendimiento = it
                                mostrarComparacion = false
                            },
                            label = { Text("Rendimiento (km/L)") },
                            isError = errorRendimiento,
                            supportingText = {
                                Text(if (errorRendimiento) "Ingresa un rendimiento mayor que cero."
                                    else "Cuántos kilómetros recorre tu auto con un litro.")
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = {
                            enfoque.clearFocus()
                            if (compararDesvios) mostrarComparacion = true else mostrarCarga = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (compararDesvios) "Comparar costo total" else "Calcular costo de carga") }
                    if (!compararDesvios && mostrarCarga && precioSeleccionado == null) {
                        Text("Selecciona una gasolinera.", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (!compararDesvios && mostrarCarga && precioSeleccionado != null && litrosValidos != null) {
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

        if (compararDesvios && gasolinerasDisponibles.isNotEmpty()) {
            if (mostrarComparacion && litrosValidos != null && rendimientoValido != null) {
                item(key = "orden") {
                    Text(
                        if (resultados.isEmpty()) "Registra el desvío en Editar gasolinera para compararla."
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
                    "Usa desvíos de un mismo trayecto. La estimación usa el precio de la estación " +
                        "y un rendimiento constante. Excluye desgaste, peajes y valor del tiempo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

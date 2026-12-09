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
import com.example.gazosmart.CoordenadaUsuario
import com.example.gazosmart.compararCostos
import com.example.gazosmart.costoCarga
import com.example.gazosmart.distanciaEstacionKm
import com.example.gazosmart.estimarTraslado
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.precioCombustible

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaCalculadora(
    listaGasolineras: List<Gasolinera>,
    gasolineraInicial: Gasolinera? = null,
    combustibleHabitual: String = "Regular",
    vehiculoActivo: Vehiculo? = null,
    ubicacionUsuario: CoordenadaUsuario? = null
) {
    var combustible by rememberSaveable(gasolineraInicial?.id, combustibleHabitual) {
        var inicial = combustibleHabitual
        if (gasolineraInicial != null && precioCombustible(gasolineraInicial, inicial) == null) {
            for (opcion in combustiblesDisponibles) {
                if (precioCombustible(gasolineraInicial, opcion) != null) {
                    inicial = opcion
                    break
                }
            }
        }
        mutableStateOf(inicial)
    }
    var gasolineraID by rememberSaveable(gasolineraInicial?.id) { mutableStateOf(gasolineraInicial?.id) }
    var litros by rememberSaveable { mutableStateOf("") }
    var rendimiento by rememberSaveable(vehiculoActivo?.id, vehiculoActivo?.rendimientoKmPorLitro) {
        mutableStateOf(vehiculoActivo?.rendimientoKmPorLitro?.toString() ?: "")
    }
    var mostrarCarga by rememberSaveable { mutableStateOf(false) }
    var mostrarComparacion by rememberSaveable { mutableStateOf(false) }
    var compararDesvios by rememberSaveable { mutableStateOf(false) }
    val enfoque = LocalFocusManager.current

    val gasolinerasDisponibles = remember(listaGasolineras, combustible) {
        listaGasolineras.filter { it.activa && precioCombustible(it, combustible) != null }
    }
    val seleccionada = gasolinerasDisponibles.firstOrNull { it.id == gasolineraID }
    val precioSeleccionado = seleccionada?.let { precioCombustible(it, combustible) }

    val cantidadLitros = litros.replace(',', '.').toDoubleOrNull()
    val litrosValidos = if (cantidadLitros != null && cantidadLitros.isFinite() && cantidadLitros > 0) {
        cantidadLitros
    } else {
        null
    }
    val kilometrosPorLitro = rendimiento.replace(',', '.').toDoubleOrNull()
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
    val resultados = remember(
        listaGasolineras,
        combustible,
        litrosValidos,
        rendimientoValido,
        mostrarComparacion,
        ubicacionUsuario
    ) {
        if (mostrarComparacion && litrosValidos != null && rendimientoValido != null) {
            compararCostos(
                lista = listaGasolineras,
                combustible = combustible,
                litros = litrosValidos,
                rendimiento = rendimientoValido,
                latUsuario = ubicacionUsuario?.latitud,
                lonUsuario = ubicacionUsuario?.longitud
            )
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
                if (vehiculoActivo != null) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "Vehículo activo: ${vehiculoActivo.nombre} (${vehiculoActivo.tipo})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "Rendimiento cargado automáticamente: ${vehiculoActivo.rendimientoKmPorLitro} km/L",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !compararDesvios,
                        onClick = { compararDesvios = false },
                        label = { Text("Una carga") }
                    )
                    FilterChip(
                        selected = compararDesvios,
                        onClick = { compararDesvios = true },
                        label = { Text("Carga + traslado") }
                    )
                }
                Text(
                    if (compararDesvios) "Compara lo que pagarías por cargar y trasladarte (usando tu GPS o el desvío registrado)."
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
                                Text(
                                    if (errorRendimiento) "Ingresa un rendimiento mayor que cero."
                                    else if (vehiculoActivo != null) "Tomado de tu vehículo activo (${vehiculoActivo.nombre})."
                                    else "Cuántos kilómetros recorre tu auto con un litro."
                                )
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

        if (!compararDesvios && mostrarCarga && seleccionada != null && precioSeleccionado != null && litrosValidos != null) {
            item(key = "resultado-carga") {
                val distKm = distanciaEstacionKm(
                    seleccionada,
                    ubicacionUsuario?.latitud,
                    ubicacionUsuario?.longitud
                ) ?: seleccionada.distanciaDesvioIdaKm
                val traslado = estimarTraslado(
                    distanciaIdaKm = distKm,
                    rendimientoKmPorLitro = rendimientoValido ?: vehiculoActivo?.rendimientoKmPorLitro,
                    precioPorLitro = precioSeleccionado
                )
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
                        if (traslado?.costoEstimadoMxn != null) {
                            Text(
                                "Traslado de ida (${String.format("%.1f", traslado.distanciaKm)} km): " +
                                    "${String.format("%.2f", traslado.litrosEstimados)} L · " +
                                    "${importeMxn(traslado.costoEstimadoMxn)} MXN",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        if (compararDesvios && gasolinerasDisponibles.isNotEmpty()) {
            if (mostrarComparacion && litrosValidos != null && rendimientoValido != null) {
                item(key = "orden") {
                    Text(
                        if (resultados.isEmpty()) "Activa el GPS o registra coordenadas/desvío en las estaciones para compararlas."
                        else "De menor a mayor costo total estimado (${resultados.size} estaciones)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(resultados.take(30), key = { it.gasolinera.id }) { resultado ->
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            InsigniaOrigenEstacion(resultado.gasolinera)
                            Text(resultado.gasolinera.nombre, style = MaterialTheme.typography.titleMedium)
                            Text("Total estimado", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "${importeMxn(resultado.total)} MXN",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text("Carga: ${importeMxn(resultado.carga)} MXN")
                            Text(
                                "Traslado ida y vuelta: ${importeMxn(resultado.extra)} MXN " +
                                    "(${String.format("%.1f", resultado.distanciaIdaUsadaKm)} km de ida)"
                            )
                        }
                    }
                }
            }
            item(key = "supuestos") {
                Text(
                    "La estimación usa el precio de la estación y el rendimiento de tu vehículo. Excluye peajes y tráfico.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

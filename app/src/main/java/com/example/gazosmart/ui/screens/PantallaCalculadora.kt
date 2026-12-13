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
import com.example.gazosmart.ResumenVisitasEstacion
import com.example.gazosmart.combustiblesDisponibles
import com.example.gazosmart.compararCostos
import com.example.gazosmart.costoCarga
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.precioCombustible

private enum class ModoCalculadora(val titulo: String) {
    CARGA("Solo carga"), CARRETERA("Costo por carretera"), DESVIO_MANUAL("Desvío manual")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PantallaCalculadora(
    listaGasolineras: List<Gasolinera>,
    gasolineraInicial: Gasolinera? = null,
    combustibleHabitual: String = "Regular",
    vehiculoActivo: Vehiculo? = null,
    ubicacionUsuario: CoordenadaUsuario? = null,
    preferencias: PreferenciasUsuario = PreferenciasUsuario(),
    destinoActivo: DestinoViaje? = null,
    resumenesVisitas: Map<Int, ResumenVisitasEstacion> = emptyMap(),
    onUbicacionActualizada: (CoordenadaUsuario) -> Unit = {}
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
    var combustiblePorCarretera by rememberSaveable(combustibleHabitual) { mutableStateOf(combustibleHabitual) }
    var litros by rememberSaveable(vehiculoActivo?.id, vehiculoActivo?.litrosHabituales) {
        mutableStateOf(vehiculoActivo?.litrosHabituales?.toString().orEmpty())
    }
    var rendimiento by rememberSaveable(vehiculoActivo?.id, vehiculoActivo?.rendimientoKmPorLitro) {
        mutableStateOf(vehiculoActivo?.rendimientoKmPorLitro?.toString() ?: "")
    }
    var mostrarCarga by rememberSaveable { mutableStateOf(false) }
    var mostrarComparacion by rememberSaveable { mutableStateOf(false) }
    var modo by rememberSaveable { mutableStateOf(ModoCalculadora.CARGA) }
    val compararDesvios = modo == ModoCalculadora.DESVIO_MANUAL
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
        mostrarComparacion
    ) {
        if (mostrarComparacion && litrosValidos != null && rendimientoValido != null) {
            compararCostos(
                lista = listaGasolineras,
                combustible = combustible,
                litros = litrosValidos,
                rendimiento = rendimientoValido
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
        item(key = "modo") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (opcion in ModoCalculadora.entries) {
                    FilterChip(
                        selected = modo == opcion,
                        onClick = { modo = opcion },
                        label = { Text(opcion.titulo) }
                    )
                }
            }
        }
        if (modo == ModoCalculadora.CARRETERA) {
            item(key = "carretera") {
                PanelCostoPorCarretera(
                    gasolineras = listaGasolineras,
                    preferencias = preferencias,
                    combustible = combustiblePorCarretera,
                    onCambiarCombustible = { combustiblePorCarretera = it },
                    vehiculoActivo = vehiculoActivo,
                    ubicacionUsuario = ubicacionUsuario,
                    destinoActivo = destinoActivo,
                    resumenesVisitas = resumenesVisitas,
                    onUbicacionActualizada = onUbicacionActualizada,
                    mostrarOtrasEstaciones = true
                )
            }
            return@LazyColumn
        }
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
                Text(
                    if (compararDesvios) "Estima la carga y el gasto de ida y vuelta con el desvío registrado en cada gasolinera."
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
                    ) { Text(if (compararDesvios) "Comparar desvíos manuales" else "Calcular costo de carga") }
                    if (!compararDesvios && mostrarCarga && precioSeleccionado == null) {
                        Text("Selecciona una gasolinera.", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (!compararDesvios && mostrarCarga && seleccionada != null && precioSeleccionado != null && litrosValidos != null) {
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
                        if (resultados.isEmpty()) "Registra el desvío de ida en las gasolineras manuales para compararlas."
                        else if (resultados.size == 1) "Una estación con desvío registrado"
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
                    "La estimación usa el precio de la estación y el rendimiento indicado. Excluye peajes, desgaste y valor del tiempo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

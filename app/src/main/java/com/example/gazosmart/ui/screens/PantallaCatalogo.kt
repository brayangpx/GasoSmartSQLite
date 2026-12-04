package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.coincideFiltros
import com.example.gazosmart.esReporteReciente
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.ultimosReportes

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaCatalogo(
    listaGasolineras: List<Gasolinera>,
    listaReportes: List<ReporteSaturacion>,
    listaEvaluaciones: List<EvaluacionServicio>,
    actualizando: Boolean,
    mensajeActualizacion: String?,
    errorActualizacion: Boolean,
    onActualizar: () -> Unit,
    onRegistrar: () -> Unit,
    onVerDetalle: (Gasolinera) -> Unit
) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var combustible by rememberSaveable { mutableStateOf("Todos") }
    var estado by rememberSaveable { mutableStateOf("Todas") }
    var saturacion by rememberSaveable { mutableStateOf("Todas") }
    var mostrarFiltros by rememberSaveable { mutableStateOf(false) }

    val filtrosActivos = mutableListOf<String>()
    if (combustible != "Todos") filtrosActivos.add(combustible)
    if (estado != "Todas") filtrosActivos.add(estado)
    if (saturacion != "Todas") filtrosActivos.add("Saturación ${saturacion.lowercase()}")
    fun limpiarFiltros() {
        combustible = "Todos"
        estado = "Todas"
        saturacion = "Todas"
    }
    val reportes = remember(listaReportes) { ultimosReportes(listaReportes) }
    val estacionesEvaluadas = remember(listaEvaluaciones) {
        val ids = mutableSetOf<Int>()
        for (evaluacion in listaEvaluaciones) {
            ids.add(evaluacion.gasolineraID)
        }
        ids
    }
    val ultimaConsulta = remember(listaGasolineras) {
        var ultimaFecha: Long? = null
        for (gasolinera in listaGasolineras) {
            val fecha = gasolinera.fechaConsulta
            if (fecha != null && (ultimaFecha == null || fecha > ultimaFecha)) {
                ultimaFecha = fecha
            }
        }
        ultimaFecha
    }
    val catalogoVacio = listaGasolineras.isEmpty()
    val resultados = remember(listaGasolineras, reportes, busqueda, combustible, estado, saturacion) {
        val estacionesEncontradas = mutableListOf<Gasolinera>()
        val textoBuscado = busqueda.trim()
        for (gasolinera in listaGasolineras) {
            val coincide = coincideFiltros(
                gasolinera = gasolinera,
                busqueda = textoBuscado,
                combustible = combustible,
                estado = estado,
                saturacion = saturacion,
                reporte = reportes[gasolinera.id]
            )
            if (coincide) estacionesEncontradas.add(gasolinera)
        }
        estacionesEncontradas
    }

    if (mostrarFiltros) {
        AlertDialog(
            onDismissRequest = { mostrarFiltros = false },
            title = { Text("Filtros del catálogo") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SelectorFiltro("Combustible", combustible, listOf("Todos") + combustiblesDisponibles) {
                        combustible = it
                    }
                    SelectorFiltro("Estado en el catálogo", estado, listOf("Todas", "Activas", "Inactivas")) {
                        estado = it
                    }
                    SelectorFiltro("Saturación", saturacion, listOf("Todas", "Baja", "Media", "Alta")) { saturacion = it }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarFiltros = false }) { Text("Listo") }
            },
            dismissButton = {
                TextButton(
                    enabled = filtrosActivos.isNotEmpty(),
                    onClick = ::limpiarFiltros
                ) { Text("Limpiar filtros") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "buscador") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = busqueda,
                    onValueChange = { busqueda = it },
                    label = { Text("Nombre o municipio") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (busqueda.isNotEmpty()) {
                            IconButton(onClick = { busqueda = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Borrar búsqueda")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { mostrarFiltros = true }) {
                        Text(if (filtrosActivos.isEmpty()) "Filtros" else "Filtros (${filtrosActivos.size})")
                    }
                    if (!catalogoVacio) {
                        TextButton(onClick = onActualizar, enabled = !actualizando) {
                            Text("Actualizar precios")
                        }
                    }
                }
                if (filtrosActivos.isNotEmpty()) {
                    Text(filtrosActivos.joinToString(" · "), style = MaterialTheme.typography.labelMedium)
                }
                if (ultimaConsulta != null) {
                    Text(
                        "Precios CNE consultados el ${fechaDeConsulta(ultimaConsulta)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (actualizando) {
                    Text("Consultando precios de la CNE…", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (mensajeActualizacion != null) {
                    Text(
                        mensajeActualizacion,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (errorActualizacion) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (catalogoVacio && !actualizando) {
            item(key = "sin-datos") {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Todavía no hay estaciones guardadas", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = onActualizar) {
                            Text(if (errorActualizacion) "Reintentar consulta" else "Actualizar precios de la CNE")
                        }
                        TextButton(onClick = onRegistrar) { Text("Registrar gasolinera") }
                    }
                }
            }
        } else if (!catalogoVacio) {
            item(key = "resultados") {
                Text(
                    when (resultados.size) {
                        0 -> "No se encontraron gasolineras"
                        1 -> "1 gasolinera"
                        else -> "${resultados.size} gasolineras"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
                if (resultados.isEmpty() && filtrosActivos.isNotEmpty()) {
                    TextButton(onClick = ::limpiarFiltros) { Text("Limpiar filtros") }
                } else if (resultados.isEmpty()) {
                    Text("Prueba con otro nombre o municipio.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        items(resultados, key = { it.id }) { gasolinera ->
            val reporte = reportes[gasolinera.id]
            val estadoGasolinera = if (gasolinera.activa) "Activa en el catálogo" else "Inactiva"
            val avisos = mutableListOf<String>()
            if (gasolinera.id !in estacionesEvaluadas) {
                avisos.add("Sin evaluaciones")
            }
            if (reporte == null || !esReporteReciente(reporte.fechaHora)) {
                avisos.add("Sin reporte reciente")
            }

            var lugar = gasolinera.municipio
            val entidad = gasolinera.entidadFederativa
            if (entidad.isNotBlank() && !entidad.equals(lugar, ignoreCase = true)) {
                lugar = if (lugar.isBlank()) entidad else "$lugar, $entidad"
            }
            OutlinedCard(onClick = { onVerDetalle(gasolinera) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(gasolinera.nombre, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                    if (lugar.isNotBlank()) {
                        Text(lugar, style = MaterialTheme.typography.bodyMedium)
                    }
                    PreciosEstacion(gasolinera)
                    Text(
                        "$estadoGasolinera · ${origenPrecio(gasolinera)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (avisos.isNotEmpty()) {
                        Text(
                            avisos.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectorFiltro(
    etiqueta: String,
    seleccionado: String,
    opciones: List<String>,
    onSeleccionar: (String) -> Unit
) {
    var abierto by remember { mutableStateOf(false) }
    Column {
        Text(etiqueta, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { abierto = true }, modifier = Modifier.fillMaxWidth()) {
                Text(seleccionado)
            }
            DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
                for (opcion in opciones) {
                    DropdownMenuItem(
                        text = { Text(opcion) },
                        onClick = {
                            onSeleccionar(opcion)
                            abierto = false
                        }
                    )
                }
            }
        }
    }
}

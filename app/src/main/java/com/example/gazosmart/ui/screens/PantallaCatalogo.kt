package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.coincideFiltros
import com.example.gazosmart.esReporteReciente
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.ultimosReportes
import java.text.DateFormat
import java.util.Date

@Composable
fun PantallaCatalogo(
    listaGasolineras: List<Gasolinera>,
    listaReportes: List<ReporteSaturacion>,
    listaEvaluaciones: List<EvaluacionServicio>,
    actualizando: Boolean,
    mensajeActualizacion: String?,
    onActualizar: () -> Unit,
    onVerDetalle: (Gasolinera) -> Unit
) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var combustible by rememberSaveable { mutableStateOf("Todos") }
    var estado by rememberSaveable { mutableStateOf("Todas") }
    var saturacion by rememberSaveable { mutableStateOf("Todas") }

    val reportes = remember(listaReportes) { ultimosReportes(listaReportes) }
    val estacionesEvaluadas = remember(listaEvaluaciones) {
        listaEvaluaciones.map { it.gasolineraID }.toSet()
    }
    val ultimaConsulta = remember(listaGasolineras) {
        listaGasolineras.mapNotNull { it.fechaConsulta }.maxOrNull()
    }
    val resultados = remember(listaGasolineras, reportes, busqueda, combustible, estado, saturacion) {
        listaGasolineras.filter { gasolinera ->
            coincideFiltros(gasolinera, busqueda.trim(), combustible, estado, saturacion, reportes[gasolinera.id])
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(onClick = onActualizar, enabled = !actualizando, modifier = Modifier.fillMaxWidth()) {
                Text(if (actualizando) "Actualizando precios…" else "Actualizar precios de la CNE")
            }
        }
        if (actualizando) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (mensajeActualizacion != null) item { Text(mensajeActualizacion) }
        if (ultimaConsulta != null) item {
            val fecha = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                .format(Date(ultimaConsulta))
            Text("Última consulta de la CNE: $fecha")
        }
        item {
            OutlinedTextField(
                value = busqueda,
                onValueChange = { busqueda = it },
                label = { Text("Nombre, municipio o permiso") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        item {
            FiltroCatalogo("Combustible", combustible, listOf("Todos", "Regular", "Premium", "Diésel")) {
                combustible = it
            }
        }
        item {
            FiltroCatalogo("Estado", estado, listOf("Todas", "Activas", "Inactivas")) { estado = it }
        }
        item {
            FiltroCatalogo("Saturación", saturacion, listOf("Todas", "Baja", "Media", "Alta")) {
                saturacion = it
            }
        }

        item {
            Text(
                when {
                    listaGasolineras.isEmpty() -> "Actualiza los precios o registra una gasolinera."
                    resultados.isEmpty() -> "No se encontraron gasolineras"
                    else -> "${resultados.size} gasolineras"
                }
            )
        }
        items(resultados, key = { it.id }) { gasolinera ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(gasolinera.nombre)
                    gasolinera.permiso?.let { Text(it) }
                    if (gasolinera.municipio.isNotBlank()) Text(gasolinera.municipio)
                    Text(if (gasolinera.activa) "Activa" else "Inactiva")
                    gasolinera.precioRegular?.let { Text("Regular: $it MXN/L") }
                    gasolinera.precioPremium?.let { Text("Premium: $it MXN/L") }
                    gasolinera.precioDiesel?.let { Text("Diésel: $it MXN/L") }
                    if (gasolinera.preciosPorConfirmar.isNotBlank()) {
                        Text("Precios por confirmar: ${gasolinera.preciosPorConfirmar}")
                    }
                    if (gasolinera.id !in estacionesEvaluadas) Text("Sin evaluaciones")
                    val reporte = reportes[gasolinera.id]
                    if (reporte == null || !esReporteReciente(reporte.fechaHora)) {
                        Text("Sin reporte reciente")
                    }
                    Button(onClick = { onVerDetalle(gasolinera) }) { Text("Ver detalle") }
                }
            }
        }
    }
}

@Composable
private fun FiltroCatalogo(
    etiqueta: String,
    seleccionado: String,
    opciones: List<String>,
    onSeleccionar: (String) -> Unit
) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        Button(onClick = { abierto = true }) { Text("$etiqueta: $seleccionado") }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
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

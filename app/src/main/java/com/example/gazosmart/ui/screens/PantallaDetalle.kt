package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.precioCombustible

@Composable
fun PantallaDetalle(
    gasolinera: Gasolinera,
    guardando: Boolean,
    onEditar: () -> Unit,
    onCalcular: () -> Unit,
    onEliminar: () -> Unit
) {
    var confirmarEliminar by rememberSaveable(gasolinera.id) { mutableStateOf(false) }
    val puedeCalcular = gasolinera.activa &&
        combustiblesDisponibles.any { precioCombustible(gasolinera, it) != null }
    val permiso = gasolinera.permiso

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(gasolinera.nombre, style = MaterialTheme.typography.headlineSmall)
            Text(
                if (gasolinera.activa) "Activa en el catálogo" else "Inactiva",
                style = MaterialTheme.typography.labelLarge
            )
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Precios guardados", style = MaterialTheme.typography.titleMedium)
                PreciosEstacion(gasolinera)
                val origen = origenPrecio(gasolinera)
                val fechaConsulta = gasolinera.fechaConsulta
                val referencia = if (fechaConsulta == null) {
                    origen
                } else {
                    "$origen · consultado el ${fechaDeConsulta(fechaConsulta)}"
                }
                Text(
                    referencia,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = onCalcular,
            enabled = puedeCalcular && !guardando,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Calcular costo de carga") }
        if (!puedeCalcular) {
            Text(
                if (gasolinera.activa) "Agrega o actualiza los precios para calcular una carga."
                else "Activa esta gasolinera para usarla en la calculadora.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Datos de la estación", style = MaterialTheme.typography.titleMedium)
            if (permiso != null) Text("Permiso: $permiso")
            if (gasolinera.marca.isNotBlank()) Text("Marca: ${gasolinera.marca}")
            if (gasolinera.direccion.isNotBlank()) Text("Dirección: ${gasolinera.direccion}")
            if (gasolinera.municipio.isNotBlank()) Text("Municipio: ${gasolinera.municipio}")
            if (gasolinera.entidadFederativa.isNotBlank()) Text("Estado: ${gasolinera.entidadFederativa}")
            val desvio = gasolinera.distanciaDesvioIdaKm
            Text(if (desvio == null) "Desvío de ida: sin registrar" else "Desvío de ida: $desvio km")
            if (permiso != null && gasolinera.municipio.isNotBlank()) {
                Text(
                    "El municipio de una estación importada puede estimarse con datos del INEGI.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        TextButton(onClick = onEditar, enabled = !guardando) { Text("Editar gasolinera") }

        if (permiso == null) {
            TextButton(onClick = { confirmarEliminar = true }, enabled = !guardando) {
                Text("Eliminar gasolinera", color = MaterialTheme.colorScheme.error)
            }
        }

        if (confirmarEliminar) {
            AlertDialog(
                onDismissRequest = { confirmarEliminar = false },
                title = { Text("Eliminar gasolinera") },
                text = { Text("¿Eliminar esta gasolinera y sus evaluaciones y reportes?") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmarEliminar = false
                        onEliminar()
                    }) { Text("Eliminar") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmarEliminar = false }) { Text("Cancelar") }
                }
            )
        }
    }
}

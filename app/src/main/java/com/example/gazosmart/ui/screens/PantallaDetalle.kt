package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.gazosmart.CoordenadaUsuario
import com.example.gazosmart.abrirRutaGoogleMaps
import com.example.gazosmart.distanciaEstacionKm
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.precioCombustible

@Composable
fun PantallaDetalle(
    gasolinera: Gasolinera,
    guardando: Boolean,
    combustibleHabitual: String = "Regular",
    vehiculoActivo: Vehiculo? = null,
    ubicacionUsuario: CoordenadaUsuario? = null,
    hablandoEstaEstacion: Boolean = false,
    onPlaticar: () -> Unit = {},
    onEditar: () -> Unit,
    onCalcular: () -> Unit,
    onEliminar: () -> Unit
) {
    val contexto = LocalContext.current
    var confirmarEliminar by rememberSaveable(gasolinera.id) { mutableStateOf(false) }
    val puedeCalcular = gasolinera.activa &&
        combustiblesDisponibles.any { precioCombustible(gasolinera, it) != null }
    val permiso = gasolinera.permiso
    val distanciaActualKm = distanciaEstacionKm(
        gasolinera,
        ubicacionUsuario?.latitud,
        ubicacionUsuario?.longitud
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InsigniaOrigenEstacion(gasolinera)
            Text(gasolinera.nombre, style = MaterialTheme.typography.headlineSmall)
            Text(
                if (gasolinera.activa) "Activa en el catálogo" else "Inactiva",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FotoEstacionVista(fotoUri = gasolinera.fotoUri, altura = 200.dp)

        // Acciones rápidas pensadas para el conductor: escuchar en voz alta e ir con Google Maps
        BotonPlaticarConductor(
            hablandoEstaEstacion = hablandoEstaEstacion,
            onClick = onPlaticar,
            textoEscuchar = "Escuchar información de la gasolinera",
            modifier = Modifier.fillMaxWidth()
        )

        BotonIrGoogleMaps(
            onClick = { abrirRutaGoogleMaps(contexto, gasolinera) },
            modifier = Modifier.fillMaxWidth()
        )

        ResumenTrasladoVehiculo(
            gasolinera = gasolinera,
            distanciaKm = distanciaActualKm,
            vehiculoActivo = vehiculoActivo,
            combustiblePreferido = combustibleHabitual
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Precios guardados", style = MaterialTheme.typography.titleMedium)
                PreciosEstacion(gasolinera, combustibleDestacado = combustibleHabitual)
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

        OutlinedButton(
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
            if (permiso != null) Text("Permiso CNE: $permiso")
            if (gasolinera.marca.isNotBlank()) Text("Marca: ${gasolinera.marca}")
            if (gasolinera.direccion.isNotBlank()) Text("Dirección: ${gasolinera.direccion}")
            if (gasolinera.municipio.isNotBlank()) Text("Municipio: ${gasolinera.municipio}")
            if (gasolinera.entidadFederativa.isNotBlank()) Text("Estado: ${gasolinera.entidadFederativa}")
            if (gasolinera.latitud != null && gasolinera.longitud != null) {
                Text(
                    "Coordenadas: ${String.format("%.5f", gasolinera.latitud)}, " +
                        String.format("%.5f", gasolinera.longitud),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            val desvio = gasolinera.distanciaDesvioIdaKm
            if (desvio != null) {
                Text("Desvío manual registrado: $desvio km")
            }
            if (permiso != null && gasolinera.municipio.isNotBlank()) {
                Text(
                    "El municipio de una estación importada puede estimarse con datos del INEGI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (permiso == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onEditar, enabled = !guardando) {
                    Text("Editar gasolinera")
                }
                TextButton(onClick = { confirmarEliminar = true }, enabled = !guardando) {
                    Text("Eliminar gasolinera", color = MaterialTheme.colorScheme.error)
                }
            }
        } else {
            Text(
                "Esta estación proviene de la API oficial de la CNE; no puede editarse ni eliminarse manualmente y se actualiza desde el catálogo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (confirmarEliminar) {
            AlertDialog(
                onDismissRequest = { confirmarEliminar = false },
                title = { Text("Eliminar gasolinera") },
                text = { Text("¿Eliminar esta gasolinera registrada manualmente junto con sus evaluaciones y reportes?") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmarEliminar = false
                        onEliminar()
                    }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmarEliminar = false }) { Text("Cancelar") }
                }
            )
        }
    }
}

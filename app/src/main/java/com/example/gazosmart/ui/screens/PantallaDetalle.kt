package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.gazosmart.CoordenadaUsuario
import com.example.gazosmart.ResumenVisitasEstacion
import com.example.gazosmart.combustiblesDisponibles
import com.example.gazosmart.costoCarga
import com.example.gazosmart.distanciaEstacionKm
import com.example.gazosmart.duracionRegistradaMs
import com.example.gazosmart.formatoTiempoEstacion
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.model.VisitaGasolinera
import com.example.gazosmart.precioCombustible
import com.example.gazosmart.validarLitrosHabituales
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PantallaDetalle(
    gasolinera: Gasolinera,
    usuarioID: Int,
    guardando: Boolean,
    combustibleHabitual: String = "Regular",
    vehiculoActivo: Vehiculo? = null,
    ubicacionUsuario: CoordenadaUsuario? = null,
    visitaActiva: VisitaGasolinera?,
    visitasRecientes: List<VisitaGasolinera>,
    resumenVisitas: ResumenVisitasEstacion? = null,
    onLlegar: () -> Unit,
    onSalir: (Long) -> Unit,
    onVerVisitaActiva: () -> Unit,
    hablandoEstaEstacion: Boolean = false,
    onPlaticar: () -> Unit = {},
    onEditar: () -> Unit,
    onCalcular: () -> Unit,
    onReportar: () -> Unit,
    onEvaluar: () -> Unit,
    onEliminar: () -> Unit
) {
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

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Precios guardados", style = MaterialTheme.typography.titleMedium)
                PreciosEstacion(gasolinera, combustibleDestacado = combustibleHabitual)
                val precio = precioCombustible(gasolinera, combustibleHabitual)
                val litros = vehiculoActivo?.litrosHabituales?.takeIf(::validarLitrosHabituales)
                if (precio != null && litros != null) {
                    val cantidad = remember { NumberFormat.getNumberInstance() }.format(litros)
                    Text("Carga de $cantidad L de $combustibleHabitual: ${importeMxn(costoCarga(litros, precio))} MXN aprox.")
                }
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
                TiempoPersonalEstacion(resumenVisitas)
            }
        }

        ResumenTrasladoVehiculo(
            gasolinera = gasolinera,
            distanciaKm = distanciaActualKm,
            vehiculoActivo = vehiculoActivo,
            combustiblePreferido = combustibleHabitual
        )

        BotonComenzarRecorrido(
            gasolinera = gasolinera,
            usuarioID = usuarioID,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedButton(
            onClick = onCalcular,
            enabled = puedeCalcular && !guardando,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Calcular carga y traslado") }
        if (!puedeCalcular) {
            Text(
                if (gasolinera.activa) "Agrega o actualiza los precios para calcular una carga."
                else "Activa esta gasolinera para usarla en la calculadora.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onReportar) { Text("Reportar fila") }
            OutlinedButton(onClick = onEvaluar) { Text("Evaluar servicio") }
        }

        RegistroVisita(
            visitaActiva = visitaActiva,
            esEstaGasolinera = visitaActiva?.gasolineraID == gasolinera.id,
            visitasRecientes = visitasRecientes,
            guardando = guardando,
            onLlegar = onLlegar,
            onSalir = onSalir,
            onVerVisitaActiva = onVerVisitaActiva
        )

        if (gasolinera.fotoUri != null) FotoEstacionVista(fotoUri = gasolinera.fotoUri, altura = 200.dp)

        BotonPlaticarConductor(
            hablandoEstaEstacion = hablandoEstaEstacion,
            onClick = onPlaticar,
            textoEscuchar = "Escuchar información de la gasolinera",
            modifier = Modifier.fillMaxWidth()
        )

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
                text = { Text("¿Eliminar esta gasolinera junto con sus evaluaciones, reportes y visitas registradas?") },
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

@Composable
private fun RegistroVisita(
    visitaActiva: VisitaGasolinera?,
    esEstaGasolinera: Boolean,
    visitasRecientes: List<VisitaGasolinera>,
    guardando: Boolean,
    onLlegar: () -> Unit,
    onSalir: (Long) -> Unit,
    onVerVisitaActiva: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tiempo en la estación", style = MaterialTheme.typography.titleMedium)
            when {
                visitaActiva == null -> {
                    Text("Marca tu llegada y tu salida para medir toda la visita, incluida la espera.")
                    Button(onClick = onLlegar, enabled = !guardando) { Text("Llegué") }
                }
                esEstaGasolinera -> {
                    CronometroVisita(visitaActiva)
                    Button(onClick = { onSalir(visitaActiva.id) }, enabled = !guardando) { Text("Salí") }
                }
                else -> {
                    Text("Tienes una visita en curso en otra gasolinera.")
                    OutlinedButton(onClick = onVerVisitaActiva) { Text("Ver visita en curso") }
                }
            }
            PermitirCronometroEnMaps()
            if (visitasRecientes.isNotEmpty()) {
                val formato = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
                Text("Visitas recientes", style = MaterialTheme.typography.titleSmall)
                for ((indice, visita) in visitasRecientes.withIndex()) {
                    val duracion = visita.duracionRegistradaMs ?: continue
                    val fecha = formato.format(Date(visita.llegadaEn))
                    val etiqueta = if (indice == 0) "Última visita · " else ""
                    Text("$etiqueta$fecha · ${formatoTiempoEstacion(duracion)}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun CronometroVisita(visita: VisitaGasolinera) {
    var ahora by remember(visita.id) { mutableLongStateOf(System.currentTimeMillis()) }
    val cicloDeVida = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(visita.id, cicloDeVida) {
        cicloDeVida.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                ahora = System.currentTimeMillis()
                delay(1000)
            }
        }
    }
    Text(formatoDuracion(visita.duracionMs(ahora)), style = MaterialTheme.typography.headlineMedium)
}

private fun formatoDuracion(duracionMs: Long): String {
    val segundos = duracionMs / 1000
    val horas = segundos / 3600
    val minutos = (segundos / 60) % 60
    val segundosRestantes = segundos % 60
    return listOf(horas, minutos, segundosRestantes).joinToString(":") { it.toString().padStart(2, '0') }
}

package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.clasificarSaturacion
import com.example.gazosmart.ultimosReportes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PantallaSaturacion(
    listaGasolineras: List<Gasolinera>,
    listaReportes: List<ReporteSaturacion>,
    guardando: Boolean,
    reporteGuardado: Boolean,
    onAtenderGuardado: () -> Unit,
    onGuardar: (ReporteSaturacion) -> Unit,
    gasolineraInicialId: Int? = null
) {
    var gasolineraID by rememberSaveable(gasolineraInicialId) { mutableStateOf(gasolineraInicialId) }
    var vehiculos by rememberSaveable { mutableStateOf("") }
    var minutos by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(reporteGuardado) {
        if (reporteGuardado) {
            error = ""
            vehiculos = ""
            minutos = ""
            onAtenderGuardado()
        }
    }
    val seleccionada = listaGasolineras.firstOrNull { it.id == gasolineraID }
    val reportes = remember(listaReportes) { ultimosReportes(listaReportes) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        if (listaGasolineras.isEmpty()) {

            Text("No hay gasolineras registradas")

        } else {

            SelectorGasolinera(listaGasolineras, seleccionada) { gasolineraID = it.id }

            Text("Registrar lo que observaste", style = MaterialTheme.typography.titleMedium)
            Text(
                "La fila y la espera estimada sirven como referencia para elegir una estación.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = vehiculos,
                onValueChange = {
                    vehiculos = it
                },
                label = {
                    Text("Vehículos en espera")
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = minutos,
                onValueChange = {
                    minutos = it
                },
                label = {
                    Text("Espera estimada (minutos)")
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (error.isNotEmpty()) {
                Text(error, color = MaterialTheme.colorScheme.error)
            }

            Button(
                enabled = !guardando,
                onClick = {

                    val id = seleccionada?.id
                    val numeroVehiculos = vehiculos.toIntOrNull()
                    val espera = minutos.toIntOrNull()

                    if (id == null ||
                        numeroVehiculos == null ||
                        espera == null) {

                        error = "Selecciona una gasolinera e ingresa los datos"

                    } else {

                        val formato = SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss",
                            Locale.getDefault()
                        )

                        val fechaHora = formato.format(Date())

                        val reporte = ReporteSaturacion(
                            gasolineraID = id,
                            vehiculosEnEspera = numeroVehiculos,
                            esperaMinutos = espera,
                            fechaHora = fechaHora
                        )

                        onGuardar(reporte)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Registrar reporte")
            }

            if (seleccionada != null) {

                HorizontalDivider()

                Text("Último reporte de ${seleccionada.nombre}")

                val reporte = reportes[seleccionada.id]

                if (reporte == null) {

                    Text("Sin reportes de saturación")

                } else {

                    Text("Vehículos en espera: ${reporte.vehiculosEnEspera}")

                    Text("Espera estimada: ${reporte.esperaMinutos} minutos")
                    Text("Nivel de saturación: ${clasificarSaturacion(reporte.vehiculosEnEspera)}")

                    Text("Fecha y hora: ${reporte.fechaHora}")

                    val formato = SimpleDateFormat(
                        "yyyy-MM-dd HH:mm:ss",
                        Locale.getDefault()
                    )

                    val fecha = formato.parse(reporte.fechaHora)

                    if (fecha != null) {

                        val antiguedad =
                            (System.currentTimeMillis() - fecha.time) / 60000

                        Text(
                            "Antigüedad aproximada: $antiguedad minutos"
                        )
                    }
                }

                Text("Los reportes son observaciones, no datos en tiempo real.")
            }
        }
    }
}

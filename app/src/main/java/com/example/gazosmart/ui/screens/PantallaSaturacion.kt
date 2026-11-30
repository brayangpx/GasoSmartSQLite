package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.clasificarSaturacion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PantallaSaturacion(
    listaGasolineras: Array<Gasolinera?>,
    totalGasolineras: Int,
    listaReportes: Array<ReporteSaturacion?>,
    totalReportes: Int,
    siguienteIDReporte: Int,
    onGuardar: (ReporteSaturacion) -> Boolean
) {

    var gasolineraID by remember {mutableStateOf<Int?>(null)}

    var menuGasolineras by remember { mutableStateOf(false) }
    var vehiculos by remember { mutableStateOf("") }
    var minutos by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var nombreGasolinera = "Seleccionar gasolinera"


    for (i in 0 until totalGasolineras) {
        val gasolinera = listaGasolineras[i]

        if (gasolinera != null &&
            gasolinera.id == gasolineraID) {
            nombreGasolinera = gasolinera.nombre
        }
    }

    var ultimoReporte: ReporteSaturacion? = null

    for (i in 0 until totalReportes) {
        val reporte = listaReportes[i]

        if (reporte != null &&
            reporte.gasolineraID == gasolineraID) {
            ultimoReporte = reporte
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text("Saturación de gasolineras")

        if (totalGasolineras == 0) {

            Text("No hay gasolineras registradas")

        } else {

            Box {

                Button(
                    onClick = {
                        menuGasolineras = true
                    }
                ) {
                    Text(nombreGasolinera)
                }

                DropdownMenu(
                    expanded = menuGasolineras,
                    onDismissRequest = {
                        menuGasolineras = false
                    }
                ) {

                    for (i in 0 until totalGasolineras) {

                        val gasolinera = listaGasolineras[i]

                        if (gasolinera != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(gasolinera.nombre)
                                },
                                onClick = {
                                    gasolineraID = gasolinera.id
                                    menuGasolineras = false
                                }
                            )
                        }
                    }
                }
            }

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
                Text(error)
            }

            Button(
                onClick = {

                    val id = gasolineraID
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
                            id = siguienteIDReporte,
                            gasolineraID = id,
                            vehiculosEnEspera = numeroVehiculos,
                            esperaMinutos = espera,
                            fechaHora = fechaHora
                        )

                        if (onGuardar(reporte)) {
                            error = ""
                            vehiculos = ""
                            minutos = ""
                        } else {
                            error = "No se pudo registrar el reporte"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Registrar reporte")
            }

            if (gasolineraID != null) {

                HorizontalDivider()

                Text("Último reporte de $nombreGasolinera")

                val reporte = ultimoReporte

                if (reporte == null) {

                    Text("Sin reportes de saturación")

                } else {

                    Text("Vehículos en espera: ${reporte.vehiculosEnEspera}")

                    Text("Espera estimada: ${reporte.esperaMinutos} minutos")
                    Text("Nivel: ${clasificarSaturacion(reporte.vehiculosEnEspera)}")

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
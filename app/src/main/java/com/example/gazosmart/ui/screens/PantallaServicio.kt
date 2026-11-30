package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.promedioEvaluacion

@Composable
fun PantallaServicio(
    listaGasolineras: Array<Gasolinera?>,
    totalGasolineras: Int,
    listaEvaluaciones: Array<EvaluacionServicio?>,
    totalEvaluaciones: Int,
    siguienteIDEvaluacion: Int,
    onGuardar: (EvaluacionServicio) -> Boolean
){

    var gasolineraID by remember { mutableStateOf<Int?>(null) }
    var menuGasolineras by remember { mutableStateOf(false) }

    var atencion by remember { mutableStateOf("") }
    var limpieza by remember { mutableStateOf("") }
    var rapidez by remember { mutableStateOf("") }
    var comentario by remember { mutableStateOf("") }
    var fecha by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    var nombreGasolinera = "Seleccionar gasolinera"

    for (i in 0 until totalGasolineras) {
        val gasolinera = listaGasolineras[i]

        if (gasolinera != null && gasolinera.id == gasolineraID) {
            nombreGasolinera = gasolinera.nombre
        }
    }

    var cantidad = 0
    var sumaPromedios = 0.0

    for (i in 0 until totalEvaluaciones) {
        val evaluacion = listaEvaluaciones[i]

        if (evaluacion != null &&
            evaluacion.gasolineraID == gasolineraID) {

            cantidad++

            sumaPromedios += promedioEvaluacion(evaluacion)
        }
    }

    Column (
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text("Evaluaciones de servicio")

        if (totalGasolineras == 0) {
            Text("No hay gasolineras registradas")
        } else {

            Box {
                Button (
                    onClick = { menuGasolineras = true }
                ) {
                    Text(nombreGasolinera)
                }

                DropdownMenu (
                    expanded = menuGasolineras,
                    onDismissRequest = { menuGasolineras = false }
                ) {

                    for (i in 0 until totalGasolineras) {
                        val gasolinera = listaGasolineras[i]

                        if (gasolinera != null) {
                            DropdownMenuItem(
                                text = { Text(gasolinera.nombre) },
                                onClick = {
                                    gasolineraID = gasolinera.id
                                    menuGasolineras = false
                                }
                            )
                        }
                    }
                }
            }

            Text("Calificaciones de 1 a 5")

            OutlinedTextField(
                value = atencion,
                onValueChange = { atencion = it },
                label = { Text("Atención") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = limpieza,
                onValueChange = { limpieza = it },
                label = { Text("Limpieza") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = rapidez,
                onValueChange = { rapidez = it },
                label = { Text("Rapidez") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = comentario,
                onValueChange = { comentario = it },
                label = { Text("Comentario (opcional)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = fecha,
                onValueChange = { fecha = it },
                label = { Text("Fecha (yyyy-MM-dd)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (error.isNotEmpty()) {
                Text(error)
            }

            Button(
                onClick = {

                    val id = gasolineraID
                    val notaAtencion = atencion.toIntOrNull()
                    val notaLimpieza = limpieza.toIntOrNull()
                    val notaRapidez = rapidez.toIntOrNull()

                    if (id == null ||
                        notaAtencion == null ||
                        notaLimpieza == null ||
                        notaRapidez == null) {

                        error = "Selecciona una gasolinera e ingresa las calificaciones"

                    } else {

                        val evaluacion = EvaluacionServicio(
                            id = siguienteIDEvaluacion,
                            gasolineraID = id,
                            atencion = notaAtencion,
                            limpieza = notaLimpieza,
                            rapidez = notaRapidez,
                            comentario = comentario,
                            fecha = fecha
                        )

                        if (onGuardar(evaluacion)) {
                            error = ""
                            atencion = ""
                            limpieza = ""
                            rapidez = ""
                            comentario = ""
                            fecha = ""
                        } else {
                            error = "No se pudo registrar la evaluación"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Registrar evaluación")
            }

            if (gasolineraID != null) {

                HorizontalDivider()

                Text("Evaluaciones de $nombreGasolinera")

                if (cantidad == 0) {
                    Text("Sin evaluaciones")
                } else {

                    Text("Cantidad de evaluaciones: $cantidad")

                    Text(
                        "Promedio general: " +
                                "%.2f".format(sumaPromedios / cantidad)
                    )

                    for (i in 0 until totalEvaluaciones) {

                        val evaluacion = listaEvaluaciones[i]

                        if (evaluacion != null &&
                            evaluacion.gasolineraID == gasolineraID) {

                            val promedio = promedioEvaluacion(evaluacion)

                            Card (
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Atención: ${evaluacion.atencion}")
                                    Text("Limpieza: ${evaluacion.limpieza}")
                                    Text("Rapidez: ${evaluacion.rapidez}")

                                    Text(
                                        "Promedio: " +
                                                "%.2f".format(promedio)
                                    )

                                    Text("Fecha: ${evaluacion.fecha}")

                                    if (evaluacion.comentario.isNotBlank()) {
                                        Text(evaluacion.comentario)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
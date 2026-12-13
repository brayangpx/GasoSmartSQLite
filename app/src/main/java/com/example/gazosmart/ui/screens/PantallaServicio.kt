package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.promedioEvaluacion

@Composable
fun PantallaServicio(
    listaGasolineras: List<Gasolinera>,
    listaEvaluaciones: List<EvaluacionServicio>,
    guardando: Boolean,
    evaluacionGuardada: Boolean,
    onAtenderGuardado: () -> Unit,
    onGuardar: (EvaluacionServicio) -> Unit,
    gasolineraInicialId: Int? = null
) {
    var gasolineraID by rememberSaveable(gasolineraInicialId) { mutableStateOf(gasolineraInicialId) }
    var atencion by rememberSaveable { mutableStateOf("") }
    var limpieza by rememberSaveable { mutableStateOf("") }
    var rapidez by rememberSaveable { mutableStateOf("") }
    var comentario by rememberSaveable { mutableStateOf("") }
    var fecha by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(evaluacionGuardada) {
        if (evaluacionGuardada) {
            error = ""
            atencion = ""
            limpieza = ""
            rapidez = ""
            comentario = ""
            fecha = ""
            onAtenderGuardado()
        }
    }

    val seleccionada = listaGasolineras.firstOrNull { it.id == gasolineraID }
    val evaluaciones = remember(listaEvaluaciones, gasolineraID) {
        listaEvaluaciones.filter { it.gasolineraID == gasolineraID }
    }

    Column (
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

            Text("Califica de 1 a 5", style = MaterialTheme.typography.titleMedium)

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
                label = { Text("Fecha de la visita (AAAA-MM-DD)") },
                placeholder = { Text("2026-12-01") },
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
                            gasolineraID = id,
                            atencion = notaAtencion,
                            limpieza = notaLimpieza,
                            rapidez = notaRapidez,
                            comentario = comentario,
                            fecha = fecha
                        )

                        onGuardar(evaluacion)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Registrar evaluación")
            }

            if (seleccionada != null) {
                HorizontalDivider()
                Text("Evaluaciones de ${seleccionada.nombre}")
                if (evaluaciones.isEmpty()) {
                    Text("Sin evaluaciones")
                } else {
                    Text("Cantidad de evaluaciones: ${evaluaciones.size}")
                    val promedio = evaluaciones.map(::promedioEvaluacion).average()
                    Text("Promedio general: ${"%.2f".format(promedio)}")

                    for (evaluacion in evaluaciones) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Atención: ${evaluacion.atencion}")
                                Text("Limpieza: ${evaluacion.limpieza}")
                                Text("Rapidez: ${evaluacion.rapidez}")
                                Text("Promedio: ${"%.2f".format(promedioEvaluacion(evaluacion))}")
                                Text("Fecha: ${evaluacion.fecha}")
                                if (evaluacion.comentario.isNotBlank()) Text(evaluacion.comentario)
                            }
                        }
                    }
                }
            }
        }
    }
}

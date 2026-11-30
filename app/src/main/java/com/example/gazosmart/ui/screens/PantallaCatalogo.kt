
package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.coincideFiltros
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.esReporteReciente
import com.example.gazosmart.model.ReporteSaturacion

@Composable
fun PantallaCatalogo(
    listaGasolineras: Array<Gasolinera?>,
    totalGasolineras: Int,
    versionDatos: Int,
    listaReportes: Array<ReporteSaturacion?>,
    totalReportes: Int,
    listaEvaluaciones: Array<EvaluacionServicio?>,
    totalEvaluaciones: Int,
    onVerDetalle: (Gasolinera) -> Unit
) {

    var busqueda by remember { mutableStateOf("") }
    var encontrados = 0

    var combustible by remember { mutableStateOf("Todos") }
    var estado by remember { mutableStateOf("Todas") }
    var saturacion by remember { mutableStateOf("Todas") }

    var menuCombustible by remember { mutableStateOf(false) }
    var menuEstado by remember { mutableStateOf(false) }
    var menuSaturacion by remember { mutableStateOf(false) }

    for (i in 0 until totalGasolineras) {

        val gasolinera = listaGasolineras[i]

        if (gasolinera != null) {

            if (coincideFiltros(
                    gasolinera,
                    busqueda,
                    combustible,
                    estado,
                    saturacion,
                    listaReportes,
                    totalReportes
                )
            ) {
                encontrados++
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text("Gasolineras")

        OutlinedTextField(
            value = busqueda,
            onValueChange = { busqueda = it },
            label = { Text("Buscar por nombre o municipio") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Box {

            Button(
                onClick = {
                    menuCombustible = true
                }
            ) {
                Text("Combustible: $combustible")
            }

            DropdownMenu(
                expanded = menuCombustible,
                onDismissRequest = {
                    menuCombustible = false
                }
            ) {

                val combustibles = listOf(
                    "Todos", "Regular", "Premium", "Diésel"
                )

                for (opcion in combustibles) {

                    DropdownMenuItem(
                        text = { Text(opcion) },
                        onClick = {
                            combustible = opcion
                            menuCombustible = false
                        }
                    )
                }
            }
        }


        Box {

            Button(
                onClick = {
                    menuEstado = true
                }
            ) {
                Text("Estado: $estado")
            }

            DropdownMenu(
                expanded = menuEstado,
                onDismissRequest = {
                    menuEstado = false
                }
            ) {

                val estados = listOf(
                    "Todas", "Activas", "Inactivas"
                )

                for (opcion in estados) {

                    DropdownMenuItem(
                        text = { Text(opcion) },
                        onClick = {
                            estado = opcion
                            menuEstado = false
                        }
                    )
                }
            }
        }

        Box {

            Button(
                onClick = {
                    menuSaturacion = true
                }
            ) {
                Text("Saturación: $saturacion")
            }

            DropdownMenu(
                expanded = menuSaturacion,
                onDismissRequest = {
                    menuSaturacion = false
                }
            ) {

                val niveles = listOf(
                    "Todas", "Baja", "Media", "Alta"
                )

                for (opcion in niveles) {

                    DropdownMenuItem(
                        text = { Text(opcion) },
                        onClick = {
                            saturacion = opcion
                            menuSaturacion = false
                        }
                    )
                }
            }
        }


        if (totalGasolineras == 0) {

            Text("No hay gasolineras registradas")

        } else if (encontrados == 0) {

            Text("No se encontraron gasolineras")

        } else {

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                for (i in 0 until totalGasolineras) {

                    val gasolinera = listaGasolineras[i]

                    if (gasolinera != null) {

                        if (coincideFiltros(
                                gasolinera,
                                busqueda,
                                combustible,
                                estado,
                                saturacion,
                                listaReportes,
                                totalReportes
                            )
                        ) {

                            item(key = "${gasolinera.id}-$versionDatos") {

                                Card(
                                    modifier = Modifier.fillMaxWidth()
                                ) {

                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {

                                        Text(gasolinera.nombre)

                                        Text(
                                            if (gasolinera.activa)
                                                "Activa"
                                            else
                                                "Inactiva"
                                        )

                                        val regular = gasolinera.precioRegular
                                        val premium = gasolinera.precioPremium
                                        val diesel = gasolinera.precioDiesel

                                        if (regular != null) {
                                            Text("Regular: $regular MXN/L")
                                        }

                                        if (premium != null) {
                                            Text("Premium: $premium MXN/L")
                                        }

                                        if (diesel != null) {
                                            Text("Diésel: $diesel MXN/L")
                                        }

                                        var tieneEvaluaciones = false
                                        for (j in 0 until totalEvaluaciones) {
                                            val evaluacion = listaEvaluaciones[j]
                                            if (evaluacion != null && evaluacion.gasolineraID == gasolinera.id) {
                                                tieneEvaluaciones = true
                                                break
                                            }
                                        }
                                        if (!tieneEvaluaciones) {
                                            Text("Sin evaluaciones")
                                        }

                                        var ultimoReporte: ReporteSaturacion? = null
                                        for (j in 0 until totalReportes) {
                                            val reporte = listaReportes[j]
                                            if (reporte != null && reporte.gasolineraID == gasolinera.id) {
                                                val anterior = ultimoReporte
                                                if (anterior == null || reporte.fechaHora > anterior.fechaHora) {
                                                    ultimoReporte = reporte
                                                }
                                            }
                                        }
                                        val reporteReciente = ultimoReporte
                                        if (reporteReciente == null || !esReporteReciente(reporteReciente.fechaHora)) {
                                            Text("Sin reporte reciente")
                                        }

                                        Button(
                                            onClick = {
                                                onVerDetalle(gasolinera)
                                            }
                                        ) {
                                            Text("Ver detalle")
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
}
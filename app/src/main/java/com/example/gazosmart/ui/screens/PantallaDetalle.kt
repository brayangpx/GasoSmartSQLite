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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.model.Gasolinera
import java.text.DateFormat
import java.util.Date

@Composable
fun PantallaDetalle(
    gasolinera: Gasolinera,
    guardando: Boolean,
    onEditar: () -> Unit,
    onEliminar: () -> Unit

){

    var confirmarEliminar by remember {
        mutableStateOf(false)
    }

    val regular = gasolinera.precioRegular
    val premium = gasolinera.precioPremium
    val diesel = gasolinera.precioDiesel


    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Detalle de gasolinera")
        Text("Nombre: ${gasolinera.nombre}")
        val permiso = gasolinera.permiso
        if (permiso != null) {
            Text("Fuente de precios: CNE")
            Text("Permiso: $permiso")
            gasolinera.fechaConsulta?.let {
                Text("Consultado: ${DateFormat.getDateTimeInstance().format(Date(it))}")
            }
        } else {
            Text("Registro manual")
        }
        if (gasolinera.marca.isNotBlank()) Text("Marca: ${gasolinera.marca}")
        if (gasolinera.direccion.isNotBlank()) Text("Dirección: ${gasolinera.direccion}")
        if (gasolinera.municipio.isNotBlank()) Text("Municipio: ${gasolinera.municipio}")
        if(gasolinera.activa){
            Text("Estado: Activa")
        }else{
            Text("Estado: Inactiva")
        }


        if (regular != null) {
            Text("Precio Regular: $regular MXN/L")
        }

        if (premium != null) {
            Text("Precio Premium: $premium MXN/L")
        }

        if (diesel != null) {
            Text("Precio Diésel: $diesel MXN/L")
        }
        if (gasolinera.preciosPorConfirmar.isNotBlank()) {
            Text("Precios por confirmar: ${gasolinera.preciosPorConfirmar}")
        }

        val desvio = gasolinera.distanciaDesvioIdaKm
        Text(if (desvio == null) "Desvío de ida sin registrar" else "Desvío adicional de ida: $desvio km")


        Button(
            onClick = onEditar,
            enabled = !guardando,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Editar")
        }

        if (permiso == null) {
            Button(
                onClick = { confirmarEliminar = true },
                enabled = !guardando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Eliminar")
            }
        } else {
            Text("Puedes desactivar esta estación en Editar.")
        }

        if(confirmarEliminar){
            AlertDialog(
                onDismissRequest = {
                    confirmarEliminar = false
                },
                title = {
                    Text("Eliminar gasolinera")
                },
                text = {
                    Text("¿Eliminar esta gasolinera y sus evaluaciones y reportes?")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmarEliminar = false
                            onEliminar()
                        }

                    ) {
                        Text("Eliminar")
                    }


                },
                dismissButton = {
                    TextButton(onClick = {
                        confirmarEliminar=false
                    }) {
                        Text("Cancelar")
                    }
                }



                )
        }


    }



}

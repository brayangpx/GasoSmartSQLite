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

@Composable
fun PantallaDetalle(
    gasolinera: Gasolinera,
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
        Text("Marca: ${gasolinera.marca}")
        Text("Direccion: ${gasolinera.direccion}")
        Text("Municipio: ${gasolinera.municipio}")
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

        Text(
            "Desvío adicional de ida: ${gasolinera.distanciaDesvioIdaKm} km"
        )


        Button(
            onClick = onEditar,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Editar")
        }

        Button(
            onClick = {
                confirmarEliminar = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Eliminar")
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
                    Text("Desea eliminar esta gasolinera?")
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
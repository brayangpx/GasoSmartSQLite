package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.validarGasolinera

@Composable
fun PantallaRegistro(
    guardando: Boolean,
    gasolineraEditar: Gasolinera? = null,
    onGuardar: (Gasolinera) -> Unit
){


    val importada = gasolineraEditar?.permiso != null
    var nombre by remember(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.nombre ?: "")
    }

    var marca by remember(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.marca ?: "")
    }

    var direccion by remember(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.direccion ?: "")
    }

    var municipio by remember(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.municipio ?: "")
    }
    var entidadFederativa by remember(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.entidadFederativa ?: "")
    }

    var precioRegular by remember(gasolineraEditar?.id) {
        mutableStateOf(
            gasolineraEditar?.precioRegular?.toString() ?: ""
        )
    }

    var precioPremium by remember(gasolineraEditar?.id) {
        mutableStateOf(
            gasolineraEditar?.precioPremium?.toString() ?: ""
        )
    }

    var precioDiesel by remember(gasolineraEditar?.id) {
        mutableStateOf(
            gasolineraEditar?.precioDiesel?.toString() ?: ""
        )
    }

    var desvio by remember(gasolineraEditar?.id) {
        mutableStateOf(
            gasolineraEditar?.distanciaDesvioIdaKm?.toString().orEmpty()
        )
    }

    var activa by remember(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.activa ?: true)
    }

    var error by remember { mutableStateOf("") }


    Column(
        modifier = Modifier.fillMaxSize().imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Datos de la estación", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = nombre,
            onValueChange = {nombre=it},
            label = { Text("Nombre") },
            readOnly = importada,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = marca,
            onValueChange = { marca = it },
            label = { Text("Marca (opcional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = direccion,
            onValueChange = { direccion = it },
            label = { Text("Dirección") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = municipio,
            onValueChange = { municipio = it },
            label = { Text("Municipio") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = entidadFederativa,
            onValueChange = { entidadFederativa = it },
            label = { Text("Estado (opcional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (importada) {
            Text("Los precios de esta estación se actualizan desde la CNE.")
        } else {
            Text("Precios por litro (MXN)", style = MaterialTheme.typography.titleMedium)
            Text("Ingresa el precio de al menos un combustible.", style = MaterialTheme.typography.bodyMedium)

            OutlinedTextField(
                value = precioRegular,
                onValueChange = {precioRegular=it},
                label = {Text("Precio Regular")},
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = precioPremium,
                onValueChange = { precioPremium = it },
                label = { Text("Precio Premium") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = precioDiesel,
                onValueChange = { precioDiesel = it },
                label = { Text("Precio Diésel") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        OutlinedTextField(
            value = desvio,
            onValueChange = { desvio = it },
            label = { Text("Desvío de ida en km (opcional)") },
            supportingText = { Text("Kilómetros de ida que agregas a tu recorrido habitual al pasar por la estación.") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal
            ),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Row (
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            Text("Gasolinera activa")

            Switch(
                checked = activa,
                onCheckedChange = { activa = it }
            )
        }

        if(error.isNotEmpty()){
            Text(
                text = error
            )
        }


        Button (
            enabled = !guardando,
            onClick = {

                val regular = precioRegular.toDoubleOrNull()
                val premium = precioPremium.toDoubleOrNull()
                val diesel = precioDiesel.toDoubleOrNull()
                val distancia = desvio.toDoubleOrNull()

                if ((precioRegular.isNotBlank() && regular == null) ||
                    (precioPremium.isNotBlank() && premium == null) ||
                    (precioDiesel.isNotBlank() && diesel == null)) {

                    error = "Ingresa precios validos"

                } else if (desvio.isNotBlank() && distancia == null) {

                    error = "Ingresa una distancia valida"

                } else {

                    val gasolinera = (gasolineraEditar ?: Gasolinera(nombre = nombre.trim())).copy(
                        nombre = nombre.trim(),
                        marca = marca.trim(),
                        direccion = direccion.trim(),
                        municipio = municipio.trim(),
                        entidadFederativa = entidadFederativa.trim(),
                        precioRegular = regular,
                        precioPremium = premium,
                        precioDiesel = diesel,
                        distanciaDesvioIdaKm = distancia,
                        activa = activa
                    )


                    if (validarGasolinera(gasolinera)) {
                        error = ""
                        onGuardar(gasolinera)
                    } else {
                        error = "Verifica los datos de la gasolinera"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (gasolineraEditar == null)
                    "Registrar gasolinera"
                else
                    "Guardar cambios"
            )
        }




    }




}

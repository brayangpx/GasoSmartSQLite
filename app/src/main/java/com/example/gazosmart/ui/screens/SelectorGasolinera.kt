package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.coincideBusqueda
import com.example.gazosmart.model.Gasolinera

@Composable
internal fun SelectorGasolinera(
    gasolineras: List<Gasolinera>,
    seleccionada: Gasolinera?,
    onSeleccionar: (Gasolinera) -> Unit
) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { abierto = true }, modifier = Modifier.fillMaxWidth()) {
        Text(seleccionada?.nombre ?: "Seleccionar gasolinera")
    }
    if (abierto) {
        var busqueda by rememberSaveable { mutableStateOf("") }
        val resultados = remember(gasolineras, busqueda) {
            gasolineras.filter { coincideBusqueda(it, busqueda.trim()) }
        }
        AlertDialog(
            onDismissRequest = { abierto = false },
            title = { Text("Seleccionar gasolinera") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = busqueda,
                        onValueChange = { busqueda = it },
                        label = { Text("Nombre o municipio") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.height(200.dp)) {
                        if (resultados.isEmpty()) item { Text("Sin resultados") }
                        items(resultados, key = { it.id }) { gasolinera ->
                            val identificador = listOf(gasolinera.municipio, gasolinera.permiso.orEmpty())
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            ListItem(
                                headlineContent = { Text(gasolinera.nombre) },
                                supportingContent = { Text(identificador) },
                                modifier = Modifier.clickable {
                                    onSeleccionar(gasolinera)
                                    abierto = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { abierto = false }) { Text("Cancelar") } }
        )
    }
}

package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.EstadisticasPrecios
import com.example.gazosmart.model.Gasolinera
import java.text.DateFormat
import java.util.Date
import java.util.Locale

internal val combustiblesDisponibles = listOf("Regular", "Premium", "Diésel")
private val localeMexico = Locale.forLanguageTag("es-MX")

internal fun importeMxn(valor: Double): String = String.format(localeMexico, "$%,.2f", valor)

internal fun fechaDeConsulta(fecha: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, localeMexico).format(Date(fecha))

internal fun origenPrecio(gasolinera: Gasolinera): String =
    if (gasolinera.permiso == null) "Registro manual" else "Reportado a la CNE"

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectorCombustible(seleccionado: String, onSeleccionar: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (opcion in combustiblesDisponibles) {
            FilterChip(
                selected = opcion == seleccionado,
                onClick = { onSeleccionar(opcion) },
                label = { Text(opcion) }
            )
        }
    }
}

@Composable
internal fun ResumenPrecios(datos: EstadisticasPrecios) {
    ImportesPorLitro(
        listOf("Mínimo" to datos.minimo, "Promedio" to datos.promedio, "Máximo" to datos.maximo)
    )
}

@Composable
internal fun PreciosEstacion(gasolinera: Gasolinera) {
    val precios = listOfNotNull(
        gasolinera.precioRegular?.let { "Regular" to it },
        gasolinera.precioPremium?.let { "Premium" to it },
        gasolinera.precioDiesel?.let { "Diésel" to it }
    )
    if (precios.isEmpty()) {
        Text("Sin precios guardados", style = MaterialTheme.typography.bodyMedium)
    } else {
        ImportesPorLitro(precios)
    }
    if (gasolinera.preciosPorConfirmar.isNotBlank()) {
        Text(
            "Precios por confirmar: ${gasolinera.preciosPorConfirmar}",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportesPorLitro(precios: List<Pair<String, Double>>) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for ((etiqueta, precio) in precios) {
            Column {
                Text(etiqueta, style = MaterialTheme.typography.labelMedium)
                Text(importeMxn(precio), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    Text(
        "MXN por litro",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

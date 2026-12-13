package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.ResumenVisitasEstacion
import com.example.gazosmart.duracionRegistradaMs
import com.example.gazosmart.formatoTiempoEstacion
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.VisitaGasolinera
import java.text.DateFormat
import java.util.Date

@Composable
internal fun PantallaMisVisitas(
    visitasTerminadas: List<VisitaGasolinera>,
    gasolineras: List<Gasolinera>,
    onVerEstacion: (Gasolinera) -> Unit
) {
    val estaciones = remember(gasolineras) { gasolineras.associateBy { it.id } }
    val formatoFecha = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (visitasTerminadas.isEmpty()) {
            item { Text("Aquí aparecerán tus visitas cuando se registre tu llegada y tu salida de una gasolinera.") }
        }
        items(visitasTerminadas, key = { it.id }) { visita ->
            val duracion = visita.duracionRegistradaMs ?: return@items
            val estacion = estaciones[visita.gasolineraID]
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { estacion?.let(onVerEstacion) },
                enabled = estacion != null
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(estacion?.nombre ?: "Gasolinera", style = MaterialTheme.typography.titleMedium)
                    Text(formatoFecha.format(Date(visita.llegadaEn)), style = MaterialTheme.typography.bodyMedium)
                    Text("${formatoTiempoEstacion(duracion)} en la estación", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
internal fun TiempoPersonalEstacion(resumen: ResumenVisitasEstacion?) {
    if (resumen == null) return
    val habitual = resumen.duracionHabitualMs
    Text(
        if (habitual == null) "Tu última visita: ${formatoTiempoEstacion(resumen.ultimaDuracionMs)} en la estación"
        else "Tiempo habitual en la estación: ${formatoTiempoEstacion(habitual)} · ${resumen.cantidad} visitas tuyas",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

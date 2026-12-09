package com.example.gazosmart.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.gazosmart.EstadisticasPrecios
import com.example.gazosmart.cargarFotoEstacion
import com.example.gazosmart.estimarTraslado
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.precioCombustible
import java.text.DateFormat
import java.util.Date
import java.util.Locale

internal val combustiblesDisponibles = listOf("Regular", "Premium", "Diésel")
private val localeMexico = Locale.forLanguageTag("es-MX")

internal fun importeMxn(valor: Double): String = String.format(localeMexico, "$%,.2f", valor)

internal fun fechaDeConsulta(fecha: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, localeMexico).format(Date(fecha))

internal fun origenPrecio(gasolinera: Gasolinera): String =
    if (gasolinera.permiso == null) "Información no verificada (registro manual)" else "Verificada (API CNE)"

@Composable
internal fun InsigniaOrigenEstacion(gasolinera: Gasolinera, modifier: Modifier = Modifier) {
    val verificada = gasolinera.esDeApi
    val colorFondo = if (verificada) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val colorTexto = if (verificada) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    Surface(
        color = colorFondo,
        contentColor = colorTexto,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (verificada) Icons.Default.Verified else Icons.Default.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (verificada) "Oficial (API CNE)" else "No verificada (Manual)",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
internal fun FotoEstacionVista(
    fotoUri: String?,
    altura: Dp = 180.dp,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = fotoUri) {
        value = cargarFotoEstacion(fotoUri)
    }
    val imagen = bitmap ?: return
    Image(
        bitmap = imagen,
        contentDescription = "Fotografía de la gasolinera",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxWidth()
            .height(altura)
            .clip(RoundedCornerShape(12.dp))
    )
}

@Composable
internal fun ResumenTrasladoVehiculo(
    gasolinera: Gasolinera,
    distanciaKm: Double?,
    vehiculoActivo: Vehiculo?,
    combustiblePreferido: String,
    modifier: Modifier = Modifier
) {
    val distanciaUsada = distanciaKm ?: gasolinera.distanciaDesvioIdaKm ?: return
    val precioRef = precioCombustible(gasolinera, combustiblePreferido)
        ?: gasolinera.precioRegular
        ?: gasolinera.precioPremium
        ?: gasolinera.precioDiesel

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.DirectionsCar,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(6.dp))
                val etiquetaDist = if (distanciaKm != null) {
                    "Distancia estimada: ${String.format(localeMexico, "%.1f", distanciaKm)} km"
                } else {
                    "Desvío registrado: ${String.format(localeMexico, "%.1f", distanciaUsada)} km"
                }
                Text(etiquetaDist, style = MaterialTheme.typography.labelLarge)
            }
            val traslado = estimarTraslado(
                distanciaIdaKm = distanciaUsada,
                rendimientoKmPorLitro = vehiculoActivo?.rendimientoKmPorLitro,
                precioPorLitro = precioRef
            )
            if (vehiculoActivo != null && traslado != null) {
                val litrosTxt = String.format(localeMexico, "%.2f", traslado.litrosEstimados)
                val costoTxt = traslado.costoEstimadoMxn?.let { " · Costo aprox. de llegada: ${importeMxn(it)} MXN" }.orEmpty()
                Text(
                    "Con ${vehiculoActivo.nombre} (${vehiculoActivo.rendimientoKmPorLitro} km/L): " +
                        "consumo de $litrosTxt L$costoTxt",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                Text(
                    "Selecciona un vehículo activo en Vehículos y ajustes para ver cuánto gastarás en llegar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun BotonPlaticarConductor(
    hablandoEstaEstacion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textoEscuchar: String = "Escuchar estación (voz)"
) {
    FilledTonalButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = if (hablandoEstaEstacion) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(if (hablandoEstaEstacion) "Detener voz" else textoEscuchar)
    }
}

@Composable
internal fun BotonIrGoogleMaps(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    texto: String = "Abrir ruta en Google Maps"
) {
    Button(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.Default.Navigation,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(texto)
    }
}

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResumenPrecios(datos: EstadisticasPrecios) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PrecioPorLitro("Mínimo", datos.minimo)
        PrecioPorLitro("Promedio", datos.promedio)
        PrecioPorLitro("Máximo", datos.maximo)
    }
    UnidadPorLitro()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PreciosEstacion(gasolinera: Gasolinera, combustibleDestacado: String? = null) {
    val regular = gasolinera.precioRegular
    val premium = gasolinera.precioPremium
    val diesel = gasolinera.precioDiesel

    if (regular == null && premium == null && diesel == null) {
        Text("Sin precios guardados", style = MaterialTheme.typography.bodyMedium)
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (regular != null) {
                PrecioPorLitro(
                    etiqueta = if (combustibleDestacado == "Regular") "Regular ★" else "Regular",
                    precio = regular,
                    destacar = true
                )
            }
            if (premium != null) {
                PrecioPorLitro(
                    etiqueta = if (combustibleDestacado == "Premium") "Premium ★" else "Premium",
                    precio = premium,
                    destacar = true
                )
            }
            if (diesel != null) {
                PrecioPorLitro(
                    etiqueta = if (combustibleDestacado == "Diésel") "Diésel ★" else "Diésel",
                    precio = diesel,
                    destacar = true
                )
            }
        }
        UnidadPorLitro()
    }

    if (gasolinera.preciosPorConfirmar.isNotBlank()) {
        Text(
            "Precios por confirmar: ${gasolinera.preciosPorConfirmar}",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun PrecioPorLitro(etiqueta: String, precio: Double, destacar: Boolean = false) {
    Column {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium)
        Text(
            importeMxn(precio),
            style = if (destacar) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun UnidadPorLitro() {
    Text(
        "MXN por litro",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

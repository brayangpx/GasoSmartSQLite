package com.example.gazosmart.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.gazosmart.ComparacionCostosCarretera
import com.example.gazosmart.CoordenadaUsuario
import com.example.gazosmart.CostoEstacionCarretera
import com.example.gazosmart.ErrorCostoPorCarretera
import com.example.gazosmart.ResumenVisitasEstacion
import com.example.gazosmart.consultarCostosPorCarretera
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.precioCombustible
import com.example.gazosmart.tienePermisoUbicacion
import kotlinx.coroutines.launch

@Composable
internal fun PanelCostoPorCarretera(
    gasolineras: List<Gasolinera>,
    preferencias: PreferenciasUsuario,
    combustible: String,
    onCambiarCombustible: (String) -> Unit,
    vehiculoActivo: Vehiculo?,
    ubicacionUsuario: CoordenadaUsuario?,
    destinoActivo: DestinoViaje?,
    resumenesVisitas: Map<Int, ResumenVisitasEstacion>,
    onUbicacionActualizada: (CoordenadaUsuario) -> Unit,
    mostrarOtrasEstaciones: Boolean = false,
    onVerDetalle: ((Gasolinera) -> Unit)? = null
) {
    val contexto = LocalContext.current
    val enfoque = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var litros by rememberSaveable(vehiculoActivo?.id, vehiculoActivo?.litrosHabituales) {
        mutableStateOf(vehiculoActivo?.litrosHabituales?.toString().orEmpty())
    }
    var rendimiento by rememberSaveable(vehiculoActivo?.id, vehiculoActivo?.rendimientoKmPorLitro) {
        mutableStateOf(vehiculoActivo?.rendimientoKmPorLitro?.toString().orEmpty())
    }
    var calculando by remember { mutableStateOf(false) }
    var permisoPendiente by rememberSaveable { mutableStateOf(false) }
    var seIntento by remember { mutableStateOf(false) }
    var resultado by remember(litros, rendimiento, combustible, destinoActivo, gasolineras, preferencias.radioBusquedaKm) {
        mutableStateOf<ComparacionCostosCarretera?>(null)
    }
    var mensaje by remember(litros, rendimiento, combustible, destinoActivo, gasolineras, preferencias.radioBusquedaKm) {
        mutableStateOf<String?>(null)
    }
    val litrosValidos = litros.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
    val rendimientoValido = rendimiento.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
    val ocupado = calculando || permisoPendiente

    fun comparar() {
        if (calculando || litrosValidos == null || rendimientoValido == null) return
        calculando = true
        resultado = null
        mensaje = null
        scope.launch {
            try {
                resultado = consultarCostosPorCarretera(
                    contexto = contexto,
                    lista = gasolineras,
                    combustible = combustible,
                    radioBusquedaKm = preferencias.radioBusquedaKm,
                    litros = litrosValidos,
                    rendimiento = rendimientoValido,
                    ubicacionPrevia = ubicacionUsuario,
                    destinoActivo = destinoActivo,
                    onUbicacionActualizada = onUbicacionActualizada
                )
            } catch (error: ErrorCostoPorCarretera) {
                mensaje = error.message
            } finally {
                calculando = false
            }
        }
    }

    val solicitarUbicacion = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permisoPendiente = false
        if (tienePermisoUbicacion(contexto)) comparar()
        else mensaje = "Concede el permiso de ubicación para calcular el costo por carretera."
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            if (destinoActivo == null) "Compara la carga y el costo de llegar por carretera."
            else "Destino del viaje: ${destinoActivo.nombre}. Se suma el costo de los kilómetros extra de la parada.",
            style = MaterialTheme.typography.bodyMedium
        )
        Text("Combustible", style = MaterialTheme.typography.labelLarge)
        SelectorCombustible(combustible, habilitado = !ocupado, onSeleccionar = onCambiarCombustible)
        OutlinedTextField(
            value = litros,
            onValueChange = { litros = it },
            label = { Text("Litros a cargar") },
            enabled = !ocupado,
            singleLine = true,
            isError = seIntento && litrosValidos == null,
            supportingText = if (seIntento && litrosValidos == null) {
                { Text("Ingresa una cantidad mayor que cero.") }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = rendimiento,
            onValueChange = { rendimiento = it },
            label = { Text("Rendimiento (km/L)") },
            enabled = !ocupado,
            singleLine = true,
            isError = seIntento && rendimientoValido == null,
            supportingText = {
                if (seIntento && rendimientoValido == null) Text("Ingresa un rendimiento mayor que cero.")
                else if (vehiculoActivo != null) Text("Vehículo activo: ${vehiculoActivo.nombre}.")
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                enfoque.clearFocus()
                seIntento = true
                if (litrosValidos == null || rendimientoValido == null) return@Button
                if (tienePermisoUbicacion(contexto)) comparar()
                else {
                    permisoPendiente = true
                    solicitarUbicacion.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
            },
            enabled = !ocupado,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (calculando) "Consultando rutas…" else "Comparar por carretera") }
        if (calculando) LinearProgressIndicator(Modifier.fillMaxWidth())
        mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        resultado?.let { comparacion ->
            val recomendada = comparacion.recomendada
            TarjetaCostoPorCarretera(
                recomendada, combustible, destinoActivo, resumenesVisitas[recomendada.gasolinera.id], recomendada = true
            ) {
                if (comparacion.ahorroMxn >= 0.01) {
                    val referencia = if (destinoActivo == null) "la más cercana" else "la de menor desvío"
                    Text("Ahorras aprox. ${importeMxn(comparacion.ahorroMxn)} MXN frente a $referencia.")
                }
                BotonComenzarRecorrido(
                    gasolinera = recomendada.gasolinera,
                    usuarioID = preferencias.usuarioID,
                    modifier = Modifier.fillMaxWidth(),
                    destinoViaje = destinoActivo
                )
                if (onVerDetalle != null) {
                    TextButton(onClick = { onVerDetalle(recomendada.gasolinera) }) { Text("Ver detalle") }
                }
            }
            if (mostrarOtrasEstaciones && comparacion.estaciones.size > 1) {
                Text("Otras estaciones comparadas", style = MaterialTheme.typography.titleMedium)
                for (estacion in comparacion.estaciones.drop(1).take(29)) {
                    TarjetaCostoPorCarretera(estacion, combustible, destinoActivo, resumenesVisitas[estacion.gasolinera.id])
                }
            }
            Text(
                "Estimación basada en los precios guardados y el rendimiento indicado. Excluye peajes, desgaste y valor del tiempo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TarjetaCostoPorCarretera(
    costo: CostoEstacionCarretera,
    combustible: String,
    destinoActivo: DestinoViaje?,
    resumenVisitas: ResumenVisitasEstacion?,
    recomendada: Boolean = false,
    acciones: @Composable () -> Unit = {}
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (recomendada) Text("Estación recomendada", color = MaterialTheme.colorScheme.primary)
            Text(costo.gasolinera.nombre, style = MaterialTheme.typography.titleMedium)
            precioCombustible(costo.gasolinera, combustible)?.let { precio ->
                Text("$combustible · ${importeMxn(precio)} MXN/L")
            }
            Text("Total estimado: ${importeMxn(costo.totalMxn)} MXN", style = MaterialTheme.typography.titleLarge)
            Text("Carga: ${importeMxn(costo.cargaMxn)} MXN")
            val tramo = if (destinoActivo == null) "Traslado de ida" else "Desvío del viaje"
            Text("$tramo: ${importeMxn(costo.trasladoMxn)} MXN · ${"%.1f".format(costo.kilometros)} km")
            TiempoPersonalEstacion(resumenVisitas)
            acciones()
        }
    }
}

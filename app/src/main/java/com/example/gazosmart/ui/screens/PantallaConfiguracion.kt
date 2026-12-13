package com.example.gazosmart.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.example.gazosmart.ServicioSacudida
import com.example.gazosmart.ServicioVisitaAutomatica
import com.example.gazosmart.FaseVisita
import com.example.gazosmart.model.PreferenciasUsuario
import com.example.gazosmart.model.Usuario
import com.example.gazosmart.model.Vehiculo
import com.example.gazosmart.tiposVehiculoDisponibles
import com.example.gazosmart.validarLitrosHabituales
import com.example.gazosmart.validarVehiculo
import kotlinx.coroutines.launch

private val radiosDisponiblesKm = listOf(5.0, 10.0, 15.0, 25.0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaConfiguracion(
    usuarios: List<Usuario>,
    usuarioActivo: Usuario,
    preferencias: PreferenciasUsuario,
    vehiculos: List<Vehiculo>,
    guardando: Boolean,
    vehiculoGuardado: Boolean,
    perfilGuardado: Boolean,
    onAtenderGuardado: () -> Unit,
    onGuardarPerfil: (String, Int?) -> Unit,
    onCambiarPerfil: (Int) -> Unit,
    onGuardarPreferencias: (PreferenciasUsuario) -> Unit,
    onGuardarVehiculo: (Vehiculo) -> Unit,
    onActivarVehiculo: (Vehiculo) -> Unit,
    onEliminarVehiculo: (Vehiculo) -> Unit,
    onProbarVoz: () -> Unit,
    abrirFormularioVehiculo: Boolean = false
) {
    var mostrarFormularioVehiculo by rememberSaveable(usuarioActivo.id, abrirFormularioVehiculo) {
        mutableStateOf(abrirFormularioVehiculo)
    }
    var vehiculoEditandoId by rememberSaveable(usuarioActivo.id, abrirFormularioVehiculo) {
        mutableStateOf(if (abrirFormularioVehiculo) vehiculos.firstOrNull { it.activo }?.id else null)
    }
    var vehiculoPorEliminar by remember(usuarioActivo.id) { mutableStateOf<Vehiculo?>(null) }
    var mostrarEditorPerfil by rememberSaveable { mutableStateOf(false) }
    var renombrarPerfil by rememberSaveable { mutableStateOf(false) }
    var aliasPerfil by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(vehiculoGuardado) {
        if (vehiculoGuardado) {
            mostrarFormularioVehiculo = false
            vehiculoEditandoId = null
            onAtenderGuardado()
        }
    }

    LaunchedEffect(perfilGuardado) {
        if (perfilGuardado) {
            mostrarEditorPerfil = false
            onAtenderGuardado()
        }
    }

    if (mostrarEditorPerfil) {
        val alias = aliasPerfil.trim()
        val perfilEditado = usuarioActivo.id.takeIf { renombrarPerfil }
        val aliasOcupado = usuarios.any { it.id != perfilEditado && it.alias.equals(alias, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { if (!guardando) mostrarEditorPerfil = false },
            title = { Text(if (renombrarPerfil) "Cambiar nombre del perfil" else "Nuevo perfil") },
            text = {
                OutlinedTextField(
                    value = aliasPerfil,
                    onValueChange = { aliasPerfil = it.take(40) },
                    label = { Text("Nombre o alias") },
                    singleLine = true,
                    isError = aliasOcupado,
                    supportingText = if (aliasOcupado) ({ Text("Ese nombre ya está en uso") }) else null,
                    enabled = !guardando
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onGuardarPerfil(alias, perfilEditado) },
                    enabled = !guardando && alias.isNotEmpty() && !aliasOcupado
                ) { Text("Guardar perfil") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarEditorPerfil = false }, enabled = !guardando) { Text("Cancelar") }
            }
        )
    }

    val vehiculoEditar = remember(vehiculos, vehiculoEditandoId) {
        vehiculos.firstOrNull { it.id == vehiculoEditandoId }
    }

    if (mostrarFormularioVehiculo) {
        DialogoFormularioVehiculo(
            vehiculoInicial = vehiculoEditar,
            combustibleRespaldo = preferencias.combustibleHabitual,
            usuarioID = usuarioActivo.id,
            guardando = guardando,
            onCancelar = {
                mostrarFormularioVehiculo = false
                vehiculoEditandoId = null
            },
            onGuardar = onGuardarVehiculo
        )
    }

    vehiculoPorEliminar?.let { objetivo ->
        AlertDialog(
            onDismissRequest = { vehiculoPorEliminar = null },
            title = { Text("Eliminar vehículo") },
            text = { Text("¿Deseas eliminar \"${objetivo.nombre}\" de tus vehículos guardados?") },
            confirmButton = {
                TextButton(onClick = {
                    vehiculoPorEliminar = null
                    onEliminarVehiculo(objetivo)
                }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { vehiculoPorEliminar = null }) { Text("Cancelar") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "perfil") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Perfiles locales", style = MaterialTheme.typography.titleLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (usuario in usuarios) {
                            FilterChip(
                                selected = usuario.id == usuarioActivo.id,
                                onClick = { onCambiarPerfil(usuario.id) },
                                enabled = !guardando,
                                label = { Text(usuario.alias) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            renombrarPerfil = false
                            aliasPerfil = ""
                            mostrarEditorPerfil = true
                        }, enabled = !guardando) { Text("Nuevo perfil") }
                        TextButton(onClick = {
                            renombrarPerfil = true
                            aliasPerfil = usuarioActivo.alias
                            mostrarEditorPerfil = true
                        }, enabled = !guardando) { Text("Cambiar nombre") }
                    }
                }
            }
        }

        item(key = "preferencias") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Preferencias de viaje", style = MaterialTheme.typography.titleLarge)
                    if (vehiculos.firstOrNull { it.activo }?.combustible == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Combustible de respaldo", style = MaterialTheme.typography.titleSmall)
                            Text("Se usa cuando el vehículo activo no tiene combustible asignado o buscas sin vehículo.",
                                style = MaterialTheme.typography.bodySmall)
                            SelectorCombustible(preferencias.combustibleHabitual) { nuevoCombustible ->
                                if (nuevoCombustible != preferencias.combustibleHabitual) {
                                    onGuardarPreferencias(preferencias.copy(combustibleHabitual = nuevoCombustible))
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Zona cercana de búsqueda", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (radio in radiosDisponiblesKm) {
                                FilterChip(
                                    selected = preferencias.radioBusquedaKm == radio,
                                    onClick = {
                                        if (preferencias.radioBusquedaKm != radio) {
                                            onGuardarPreferencias(preferencias.copy(radioBusquedaKm = radio))
                                        }
                                    },
                                    label = { Text("${radio.toInt()} km") }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Copiloto de voz automático", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Te platica en voz alta los datos de la gasolinera recomendada antes de iniciar la ruta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferencias.vozAutomatica,
                            onCheckedChange = { activada ->
                                onGuardarPreferencias(preferencias.copy(vozAutomatica = activada))
                            }
                        )
                    }

                    FilledTonalButton(onClick = onProbarVoz, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Probar voz del copiloto")
                    }
                }
            }
        }

        item(key = "cronometro_maps") {
            val contexto = LocalContext.current
            val seguimiento by ServicioVisitaAutomatica.estado.collectAsState()
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cronómetro en Google Maps", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Con ubicación precisa, GazoSmart registra la llegada y salida durante el recorrido.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermitirCronometroEnMaps()
                    if (seguimiento?.fase?.let { it != FaseVisita.ERROR } == true) {
                        TextButton(onClick = {
                            contexto.stopService(Intent(contexto, ServicioVisitaAutomatica::class.java))
                        }) { Text("Detener seguimiento por GPS") }
                    }
                }
            }
        }

        item(key = "gesto_segundo_plano") {
            AjusteSacudidaSegundoPlano()
        }

        item(key = "encabezado-vehiculos") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Mis vehículos", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "El vehículo activo se usa automáticamente para estimar litros y costo de traslado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        vehiculoEditandoId = null
                        mostrarFormularioVehiculo = true
                    },
                    enabled = !guardando
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Agregar")
                }
            }
        }

        if (vehiculos.isEmpty()) {
            item(key = "sin-vehiculos") {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Aún no tienes vehículos registrados", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Registra tu automóvil, camioneta o motocicleta con su rendimiento en km/L para no volver a escribirlo en cada cálculo.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        OutlinedButton(
                            onClick = {
                                vehiculoEditandoId = null
                                mostrarFormularioVehiculo = true
                            }
                        ) {
                            Icon(Icons.Default.DirectionsCar, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Registrar mi primer vehículo")
                        }
                    }
                }
            }
        } else {
            items(vehiculos, key = { it.id }) { vehiculo ->
                val colores = if (vehiculo.activo) {
                    CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    )
                } else {
                    CardDefaults.outlinedCardColors()
                }
                OutlinedCard(
                    colors = colores,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(vehiculo.nombre, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${vehiculo.tipo} · ${vehiculo.combustible ?: preferencias.combustibleHabitual} · " +
                                        "${vehiculo.rendimientoKmPorLitro} km/L",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        vehiculoEditandoId = vehiculo.id
                                        mostrarFormularioVehiculo = true
                                    },
                                    enabled = !guardando
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar vehículo")
                                }
                                IconButton(
                                    onClick = { vehiculoPorEliminar = vehiculo },
                                    enabled = !guardando
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Eliminar vehículo",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        if (vehiculo.activo) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Vehículo activo para todos tus cálculos",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onActivarVehiculo(vehiculo) },
                                enabled = !guardando,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Usar como vehículo activo")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AjusteSacudidaSegundoPlano() {
    val contexto = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val activo by ServicioSacudida.activo.collectAsState()
    val tieneAcelerometro = remember(contexto) {
        val sensores = contexto.getSystemService(SensorManager::class.java)
        sensores?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true) != null ||
            sensores?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    }
    val permisoNotificaciones = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    fun activar() {
        val servicio = Intent(contexto, ServicioSacudida::class.java)
        val iniciado = runCatching { ContextCompat.startForegroundService(contexto, servicio) }.isSuccess
        if (!iniciado) {
            Toast.makeText(contexto, "No se pudo activar el gesto.", Toast.LENGTH_SHORT).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val permisoApertura = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        scope.launch {
            lifecycle.withResumed {
                if (Settings.canDrawOverlays(contexto)) activar()
            }
        }
    }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Gesto con la pantalla apagada",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium
                )
                Switch(
                    checked = activo,
                    enabled = tieneAcelerometro,
                    onCheckedChange = { habilitar ->
                        when {
                            !habilitar -> contexto.stopService(Intent(contexto, ServicioSacudida::class.java))
                            Settings.canDrawOverlays(contexto) -> activar()
                            else -> {
                                try {
                                    permisoApertura.launch(
                                        Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            "package:${contexto.packageName}".toUri()
                                        )
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(
                                        contexto,
                                        "Habilita «Mostrar sobre otras apps» para GazoSmart en Ajustes.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    }
                )
            }
            Text(
                when {
                    !tieneAcelerometro -> "Este teléfono no tiene acelerómetro disponible."
                    activo -> "Sacude el teléfono para abrir el menú de búsqueda rápida."
                    else -> "Permite «Mostrar sobre otras apps» para abrir el menú al sacudir el teléfono."
                },
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoFormularioVehiculo(
    vehiculoInicial: Vehiculo?,
    combustibleRespaldo: String,
    usuarioID: Int,
    guardando: Boolean,
    onCancelar: () -> Unit,
    onGuardar: (Vehiculo) -> Unit
) {
    var nombre by rememberSaveable(vehiculoInicial?.id) { mutableStateOf(vehiculoInicial?.nombre ?: "") }
    var tipo by rememberSaveable(vehiculoInicial?.id) {
        mutableStateOf(vehiculoInicial?.tipo ?: tiposVehiculoDisponibles.first())
    }
    var combustible by rememberSaveable(vehiculoInicial?.id) {
        mutableStateOf(vehiculoInicial?.combustible ?: combustibleRespaldo)
    }
    var rendimiento by rememberSaveable(vehiculoInicial?.id) {
        mutableStateOf(vehiculoInicial?.rendimientoKmPorLitro?.toString() ?: "")
    }
    var litrosHabituales by rememberSaveable(vehiculoInicial?.id) {
        mutableStateOf(vehiculoInicial?.litrosHabituales?.toString() ?: "")
    }
    var marcarActivo by rememberSaveable(vehiculoInicial?.id) {
        mutableStateOf(vehiculoInicial?.activo ?: true)
    }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (vehiculoInicial == null) "Registrar vehículo" else "Editar vehículo") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = {
                        nombre = it
                        error = ""
                    },
                    label = { Text("Nombre o alias (ej. Mi Versa)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tipo de vehículo", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (opcionTipo in tiposVehiculoDisponibles) {
                        FilterChip(
                            selected = tipo == opcionTipo,
                            onClick = { tipo = opcionTipo },
                            label = { Text(opcionTipo) }
                        )
                    }
                }

                Text("Combustible", style = MaterialTheme.typography.labelLarge)
                SelectorCombustible(combustible) { combustible = it }

                OutlinedTextField(
                    value = rendimiento,
                    onValueChange = {
                        rendimiento = it
                        error = ""
                    },
                    label = { Text("Rendimiento (km/L)") },
                    supportingText = { Text("Kilómetros que recorre con 1 litro (ej. 14.5)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = litrosHabituales,
                    onValueChange = {
                        litrosHabituales = it
                        error = ""
                    },
                    label = { Text("Litros habituales de carga") },
                    supportingText = { Text("Para la opción Menor costo total del gesto") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Usar como vehículo activo")
                    Switch(checked = marcarActivo, onCheckedChange = { marcarActivo = it })
                }

                if (error.isNotEmpty()) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !guardando,
                onClick = {
                    val kmL = rendimiento.replace(',', '.').toDoubleOrNull()
                    if (kmL == null) {
                        error = "Ingresa un rendimiento numérico válido en km/L"
                        return@Button
                    }
                    val litros = litrosHabituales.trim().replace(',', '.').toDoubleOrNull()
                    if (litrosHabituales.isNotBlank() && (litros == null || !validarLitrosHabituales(litros))) {
                        error = "Ingresa una cantidad de litros mayor a cero"
                        return@Button
                    }
                    val candidato = Vehiculo(
                        id = vehiculoInicial?.id ?: 0,
                        nombre = nombre.trim(),
                        tipo = tipo,
                        rendimientoKmPorLitro = kmL,
                        activo = marcarActivo,
                        usuarioID = usuarioID,
                        litrosHabituales = litros,
                        combustible = combustible
                    )
                    if (!validarVehiculo(candidato)) {
                        error = "Completa el nombre y un rendimiento entre 0.1 y 150 km/L"
                    } else {
                        onGuardar(candidato)
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}

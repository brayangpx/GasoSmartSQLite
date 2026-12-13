package com.example.gazosmart.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.gazosmart.CoordenadaUsuario
import com.example.gazosmart.copiarFotoAlmacenamientoInterno
import com.example.gazosmart.crearArchivoFotoCamara
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.obtenerUbicacionActual
import com.example.gazosmart.tienePermisoUbicacion
import com.example.gazosmart.validarCoordenadas
import com.example.gazosmart.validarGasolinera
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaRegistro(
    guardando: Boolean,
    gasolineraEditar: Gasolinera? = null,
    ubicacionActual: CoordenadaUsuario? = null,
    onUbicacionObtenida: (CoordenadaUsuario) -> Unit = {},
    onGuardar: (Gasolinera) -> Unit
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()

    var nombre by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.nombre ?: "")
    }
    var marca by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.marca ?: "")
    }
    var direccion by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.direccion ?: "")
    }
    var municipio by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.municipio ?: "")
    }
    var entidadFederativa by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.entidadFederativa ?: "")
    }
    var precioRegular by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.precioRegular?.toString() ?: "")
    }
    var precioPremium by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.precioPremium?.toString() ?: "")
    }
    var precioDiesel by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.precioDiesel?.toString() ?: "")
    }
    var latitudTexto by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.latitud?.toString() ?: "")
    }
    var longitudTexto by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.longitud?.toString() ?: "")
    }
    var desvio by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.distanciaDesvioIdaKm?.toString().orEmpty())
    }
    var fotoUri by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.fotoUri)
    }
    var rutaFotoPendienteCamara by rememberSaveable { mutableStateOf<String?>(null) }
    var activa by rememberSaveable(gasolineraEditar?.id) {
        mutableStateOf(gasolineraEditar?.activa ?: true)
    }
    var obteniendoGps by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun capturarGps() {
        if (obteniendoGps) return
        obteniendoGps = true
        scope.launch {
            val coord = obtenerUbicacionActual(contexto)
            obteniendoGps = false
            if (coord != null) {
                latitudTexto = String.format(java.util.Locale.US, "%.6f", coord.latitud)
                longitudTexto = String.format(java.util.Locale.US, "%.6f", coord.longitud)
                onUbicacionObtenida(coord)
                error = ""
            } else {
                error = "No se pudo leer el GPS. Verifica que la ubicación del dispositivo esté encendida."
            }
        }
    }

    val lanzadorPermisoUbicacion = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (concedido) {
            capturarGps()
        } else {
            error = "Autoriza el permiso de ubicación para llenar las coordenadas automáticamente."
        }
    }

    val lanzadorCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { exito ->
        if (exito && rutaFotoPendienteCamara != null) {
            fotoUri = rutaFotoPendienteCamara
        }
        rutaFotoPendienteCamara = null
    }

    val lanzadorGaleria = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uriSeleccionada: Uri? ->
        if (uriSeleccionada != null) {
            scope.launch {
                val rutaInterna = copiarFotoAlmacenamientoInterno(contexto, uriSeleccionada)
                if (rutaInterna != null) {
                    fotoUri = rutaInterna
                } else {
                    error = "No se pudo guardar la fotografía seleccionada."
                }
            }
        }
    }

    if (gasolineraEditar?.esDeApi == true) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Estación oficial de la CNE", style = MaterialTheme.typography.titleLarge)
            Text("Las estaciones obtenidas mediante la API no pueden editarse manualmente; sus datos se actualizan directamente desde la CNE.")
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Registro manual · Información no verificada",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    "Esta estación se guardará en tu teléfono y se identificará como información no verificada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        Text("Datos de la estación", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = nombre,
            onValueChange = { nombre = it },
            label = { Text("Nombre de la gasolinera") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = marca,
            onValueChange = { marca = it },
            label = { Text("Marca (opcional, ej. Pemex, Mobil)") },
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

        Text("Ubicación GPS", style = MaterialTheme.typography.titleMedium)
        Text(
            "Captura tu GPS actual o ingresa las coordenadas para calcular distancias y abrir rutas exactas en Google Maps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FilledTonalButton(
            onClick = {
                if (ubicacionActual != null && latitudTexto.isBlank() && longitudTexto.isBlank()) {
                    latitudTexto = String.format(java.util.Locale.US, "%.6f", ubicacionActual.latitud)
                    longitudTexto = String.format(java.util.Locale.US, "%.6f", ubicacionActual.longitud)
                } else if (tienePermisoUbicacion(contexto)) {
                    capturarGps()
                } else {
                    lanzadorPermisoUbicacion.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            enabled = !obteniendoGps,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (obteniendoGps) "Obteniendo ubicación…" else "Usar mi ubicación actual (GPS)")
        }
        if (obteniendoGps) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = latitudTexto,
                onValueChange = { latitudTexto = it },
                label = { Text("Latitud (ej. 20.6736)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = longitudTexto,
                onValueChange = { longitudTexto = it },
                label = { Text("Longitud (ej. -103.344)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Text("Precios por litro (MXN)", style = MaterialTheme.typography.titleMedium)
        Text("Ingresa el precio de al menos un combustible.", style = MaterialTheme.typography.bodyMedium)

        OutlinedTextField(
            value = precioRegular,
            onValueChange = { precioRegular = it },
            label = { Text("Precio Regular") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = precioPremium,
            onValueChange = { precioPremium = it },
            label = { Text("Precio Premium") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = precioDiesel,
            onValueChange = { precioDiesel = it },
            label = { Text("Precio Diésel") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Text("Fotografía (opcional)", style = MaterialTheme.typography.titleMedium)
        FotoEstacionVista(fotoUri = fotoUri, altura = 180.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    runCatching {
                        val (rutaArchivo, uriCamara) = crearArchivoFotoCamara(contexto)
                        rutaFotoPendienteCamara = rutaArchivo
                        lanzadorCamara.launch(uriCamara)
                    }.onFailure {
                        error = "No se encontró una cámara disponible en este dispositivo."
                    }
                }
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Tomar foto")
            }
            OutlinedButton(onClick = { lanzadorGaleria.launch("image/*") }) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Elegir de galería")
            }
            if (!fotoUri.isNullOrBlank()) {
                TextButton(onClick = { fotoUri = null }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Quitar foto")
                }
            }
        }

        OutlinedTextField(
            value = desvio,
            onValueChange = { desvio = it },
            label = { Text("Desvío de ida en km (opcional)") },
            supportingText = { Text("Kilómetros adicionales a tu ruta habitual si no usas GPS.") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Gasolinera activa en búsquedas")
            Switch(
                checked = activa,
                onCheckedChange = { activa = it }
            )
        }

        if (error.isNotEmpty()) {
            Text(text = error, color = MaterialTheme.colorScheme.error)
        }

        Button(
            enabled = !guardando,
            onClick = {
                val regular = precioRegular.replace(',', '.').toDoubleOrNull()
                val premium = precioPremium.replace(',', '.').toDoubleOrNull()
                val diesel = precioDiesel.replace(',', '.').toDoubleOrNull()
                val distancia = desvio.replace(',', '.').toDoubleOrNull()
                val lat = latitudTexto.trim().replace(',', '.').toDoubleOrNull()
                val lon = longitudTexto.trim().replace(',', '.').toDoubleOrNull()

                val tieneTextoCoordIncompleto =
                    (latitudTexto.isNotBlank() && lat == null) ||
                        (longitudTexto.isNotBlank() && lon == null) ||
                        (latitudTexto.isNotBlank() != longitudTexto.isNotBlank())

                if ((precioRegular.isNotBlank() && regular == null) ||
                    (precioPremium.isNotBlank() && premium == null) ||
                    (precioDiesel.isNotBlank() && diesel == null)
                ) {
                    error = "Ingresa precios numéricos válidos."
                } else if (desvio.isNotBlank() && distancia == null) {
                    error = "Ingresa una distancia de desvío válida."
                } else if (tieneTextoCoordIncompleto || !validarCoordenadas(lat, lon)) {
                    error = "Ingresa tanto latitud (-90 a 90) como longitud (-180 a 180) válidas, o déjalas vacías."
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
                        latitud = lat,
                        longitud = lon,
                        fotoUri = fotoUri,
                        distanciaDesvioIdaKm = distancia,
                        activa = activa,
                        permiso = null
                    )

                    if (validarGasolinera(gasolinera)) {
                        error = ""
                        onGuardar(gasolinera)
                    } else {
                        error = "Completa nombre, dirección, municipio y al menos un precio mayor que cero."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (gasolineraEditar == null) "Registrar gasolinera manual" else "Guardar cambios")
        }
    }
}

package com.example.gazosmart.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.gazosmart.DireccionEncontrada
import com.example.gazosmart.PuntoRuta
import com.example.gazosmart.buscarDireccionDelPunto
import com.example.gazosmart.buscarDirecciones
import com.example.gazosmart.model.DestinoViaje
import com.example.gazosmart.puntoRuta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale

private val guardarSeleccionDestino = listSaver<DireccionEncontrada?, Any>(
    save = { it?.let { direccion -> listOf(direccion.etiqueta, direccion.punto.latitud, direccion.punto.longitud) }.orEmpty() },
    restore = { DireccionEncontrada(it[0] as String, PuntoRuta(it[1] as Double, it[2] as Double)) }
)

@Composable
internal fun PantallaDestinos(
    usuarioID: Int,
    destinos: List<DestinoViaje>,
    ubicacionActual: PuntoRuta?,
    guardando: Boolean,
    destinoGuardado: Boolean,
    onAtenderGuardado: () -> Unit,
    onGuardar: (DestinoViaje) -> Unit,
    onElegir: (Int) -> Unit,
    onEliminar: (DestinoViaje) -> Unit
) {
    var idEditando by rememberSaveable(usuarioID) { mutableStateOf<Int?>(null) }
    var abrirMapaPrimero by rememberSaveable(usuarioID) { mutableStateOf(false) }
    var porEliminar by remember(usuarioID) { mutableStateOf<DestinoViaje?>(null) }

    LaunchedEffect(destinoGuardado) {
        if (destinoGuardado) {
            idEditando = null
            onAtenderGuardado()
        }
    }

    porEliminar?.let { destino ->
        AlertDialog(
            onDismissRequest = { porEliminar = null },
            title = { Text("¿Eliminar ${destino.nombre}?") },
            confirmButton = {
                TextButton(onClick = {
                    porEliminar = null
                    onEliminar(destino)
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { porEliminar = null }) { Text("Cancelar") } }
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val id = idEditando
        if (id != null) {
            key(usuarioID, id) {
                FormularioDestino(
                    usuarioID = usuarioID,
                    inicial = destinos.firstOrNull { it.id == id },
                    ubicacionActual = ubicacionActual,
                    abrirMapaPrimero = abrirMapaPrimero,
                    guardando = guardando,
                    onCancelar = { idEditando = null },
                    onGuardar = onGuardar
                )
            }
        } else {
            Button(
                onClick = {
                    abrirMapaPrimero = false
                    idEditando = 0
                },
                enabled = !guardando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Buscar una dirección")
            }
            OutlinedButton(
                onClick = {
                    abrirMapaPrimero = true
                    idEditando = 0
                },
                enabled = !guardando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Elegir en el mapa")
            }
            Text("Destinos guardados", style = MaterialTheme.typography.titleMedium)
            val favoritos = destinos.filter { it.favorito }
            if (favoritos.isEmpty()) {
                Text("Guarda una dirección como Casa o Trabajo para elegirla con un toque.")
            }
            for (destino in favoritos) {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(destino.nombre, style = MaterialTheme.typography.titleMedium)
                        Text(destino.direccion, style = MaterialTheme.typography.bodyMedium)
                        if (destino.activo) Text("Destino activo", color = MaterialTheme.colorScheme.primary)
                        Row {
                            if (!destino.activo) {
                                TextButton(onClick = { onElegir(destino.id) }, enabled = !guardando) { Text("Usar") }
                            }
                            TextButton(onClick = {
                                abrirMapaPrimero = false
                                idEditando = destino.id
                            }, enabled = !guardando) { Text("Editar") }
                            TextButton(onClick = { porEliminar = destino }, enabled = !guardando) { Text("Eliminar") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormularioDestino(
    usuarioID: Int,
    inicial: DestinoViaje?,
    ubicacionActual: PuntoRuta?,
    abrirMapaPrimero: Boolean,
    guardando: Boolean,
    onCancelar: () -> Unit,
    onGuardar: (DestinoViaje) -> Unit
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    var nombre by rememberSaveable { mutableStateOf(inicial?.nombre.orEmpty()) }
    var consulta by rememberSaveable { mutableStateOf(inicial?.direccion.orEmpty()) }
    var seleccion by rememberSaveable(stateSaver = guardarSeleccionDestino) {
        mutableStateOf(inicial?.let {
            DireccionEncontrada(it.direccion, it.puntoRuta())
        })
    }
    var resultados by remember { mutableStateOf(emptyList<DireccionEncontrada>()) }
    var buscando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var mostrarMapa by rememberSaveable { mutableStateOf(abrirMapaPrimero) }
    var ubicandoPunto by remember { mutableStateOf(false) }
    val ocupado = buscando || ubicandoPunto || guardando

    fun seleccionar(direccion: DireccionEncontrada) {
        consulta = direccion.etiqueta
        seleccion = direccion
        resultados = emptyList()
        mensaje = null
    }

    fun guardar(direccion: DireccionEncontrada, favorito: Boolean) {
        onGuardar(
            DestinoViaje(
                id = inicial?.id ?: 0,
                usuarioID = usuarioID,
                nombre = nombre.trim().ifBlank { direccion.etiqueta },
                direccion = direccion.etiqueta,
                latitud = direccion.punto.latitud,
                longitud = direccion.punto.longitud,
                favorito = favorito,
                activo = inicial == null
            )
        )
    }

    if (mostrarMapa) {
        SelectorMapaDestino(
            centroInicial = seleccion?.punto ?: ubicacionActual,
            permitirFavorito = inicial == null,
            onCerrar = {
                mostrarMapa = false
                if (abrirMapaPrimero && consulta.isBlank()) onCancelar()
            },
            onElegir = { punto, comoFavorito ->
                mostrarMapa = false
                ubicandoPunto = true
                scope.launch {
                    try {
                        val direccionAnterior = seleccion?.takeIf { it.punto == punto }?.etiqueta
                        val etiqueta = direccionAnterior ?: try {
                            buscarDireccionDelPunto(contexto, punto)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                        val direccion = DireccionEncontrada(
                            etiqueta ?: String.format(Locale.ROOT, "Punto en el mapa (%.5f, %.5f)", punto.latitud, punto.longitud),
                            punto
                        )
                        seleccionar(direccion)
                        if (inicial == null && !comoFavorito) guardar(direccion, favorito = false)
                    } finally {
                        ubicandoPunto = false
                    }
                }
            }
        )
    }

    Text(if (inicial == null) "Nuevo destino" else "Editar destino", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        value = consulta,
        onValueChange = {
            consulta = it
            seleccion = null
            resultados = emptyList()
            mensaje = null
        },
        label = { Text("Dirección, colonia o ciudad") },
        singleLine = true,
        enabled = !ocupado,
        modifier = Modifier.fillMaxWidth()
    )
    if (seleccion == null) {
        Button(
            onClick = {
                buscando = true
                mensaje = null
                scope.launch {
                    try {
                        resultados = buscarDirecciones(contexto, consulta.trim())
                        if (resultados.isEmpty()) mensaje = "No encontramos esa dirección. Agrega la ciudad o el código postal."
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        mensaje = "No se pudo buscar la dirección. Revisa tu conexión e inténtalo de nuevo."
                    } finally {
                        buscando = false
                    }
                }
            },
            enabled = consulta.isNotBlank() && !ocupado
        ) { Text("Buscar") }
        for (resultado in resultados) {
            OutlinedCard(
                onClick = { seleccionar(resultado) },
                enabled = !ocupado,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(resultado.etiqueta, Modifier.padding(12.dp))
            }
        }
    }
    if (buscando || ubicandoPunto) LinearProgressIndicator(Modifier.fillMaxWidth())
    mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    TextButton(onClick = { mostrarMapa = true }, enabled = !ocupado) {
        Text(if (seleccion == null) "Elegir en el mapa" else "Ver en el mapa")
    }
    seleccion?.let { direccion ->
        if (inicial == null) {
            Button(onClick = { guardar(direccion, false) }, enabled = !ocupado, modifier = Modifier.fillMaxWidth()) {
                Text("Usar solo para este viaje")
            }
        }
        OutlinedTextField(
            value = nombre,
            onValueChange = { nombre = it },
            label = { Text("Nombre del favorito (ej. Trabajo)") },
            singleLine = true,
            enabled = !ocupado,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = { guardar(direccion, true) }, enabled = !ocupado) {
            Text(if (inicial == null) "Guardar favorito y usar" else "Guardar cambios")
        }
    }
    TextButton(onClick = onCancelar, enabled = !guardando) { Text("Cancelar") }
}

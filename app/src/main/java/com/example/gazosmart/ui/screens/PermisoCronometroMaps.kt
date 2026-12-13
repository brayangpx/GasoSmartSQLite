package com.example.gazosmart.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.gazosmart.ServicioCronometroMaps

@Composable
internal fun PermitirCronometroEnMaps() {
    val contexto = LocalContext.current
    var permitido by remember(contexto) { mutableStateOf(Settings.canDrawOverlays(contexto)) }
    var mostrar by remember(contexto) { mutableStateOf(ServicioCronometroMaps.mostrarSobreMaps(contexto)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permitido = Settings.canDrawOverlays(contexto)
        mostrar = ServicioCronometroMaps.mostrarSobreMaps(contexto)
    }

    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
            value = mostrar,
            role = Role.Switch,
            onValueChange = { activar ->
                mostrar = activar
                ServicioCronometroMaps.guardarMostrarSobreMaps(contexto, activar)
            }
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Ventana flotante del cronómetro", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Switch(checked = mostrar, onCheckedChange = null)
    }
    if (mostrar && !permitido) {
        Text(
            "Concede el permiso de Android para mostrar la ventana sobre Maps.",
            style = MaterialTheme.typography.bodySmall
        )
        TextButton(onClick = {
            try {
                contexto.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${contexto.packageName}".toUri())
                )
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    contexto,
                    "Busca «Mostrar sobre otras apps» para GazoSmart en Ajustes",
                    Toast.LENGTH_LONG
                ).show()
            }
        }) {
            Text("Permitir sobre otras apps")
        }
    }
}

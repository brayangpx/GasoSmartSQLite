package com.example.gazosmart

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.gazosmart.data.DatosGasolineras
import com.example.gazosmart.data.GasoSmartDatabase
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.ui.screens.DialogoBusquedaRapida
import com.example.gazosmart.ui.theme.GAZOSMARTTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class BusquedaRapidaActivity : ComponentActivity() {
    private var rutaIniciada = false
    private var confirmacionLegacy: CompletableDeferred<Boolean>? = null
    private val confirmarCredenciales = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        confirmacionLegacy?.complete(resultado.resultCode == RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rutaIniciada = savedInstanceState?.getBoolean("rutaIniciada") == true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        enableEdgeToEdge()
        setContent { GAZOSMARTTheme { BusquedaRapida() } }
    }

    override fun onResume() {
        super.onResume()
        if (rutaIniciada) finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        rutaIniciada = false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("rutaIniciada", rutaIniciada)
        super.onSaveInstanceState(outState)
    }

    @Composable
    private fun BusquedaRapida() {
        val narrador = rememberNarradorVoz()
        var datos by remember { mutableStateOf<DatosGasolineras?>(null) }
        var ubicacion by remember { mutableStateOf<CoordenadaUsuario?>(null) }
        var errorCarga by remember { mutableStateOf(false) }
        var intento by remember { mutableStateOf(0) }
        LaunchedEffect(intento) {
            errorCarga = false
            try {
                val repositorio = GasolineraRepository(
                    GasoSmartDatabase.obtener(applicationContext), applicationContext
                )
                datos = repositorio.observarDatos().first()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BusquedaRapida", "No se pudo abrir el catálogo", e)
                errorCarga = true
            }
        }

        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
                val actuales = datos
                when {
                    actuales != null -> Box(Modifier.verticalScroll(rememberScrollState())) {
                        DialogoBusquedaRapida(
                            gasolineras = actuales.gasolineras,
                            preferencias = actuales.preferencias,
                            combustible = actuales.combustibleActual,
                            vehiculoActivo = actuales.vehiculoActivo,
                            destinoActivo = actuales.destinoActivo,
                            ubicacionActual = ubicacion,
                            narrador = narrador,
                            onUbicacionObtenida = { ubicacion = it },
                            onCerrar = ::finish,
                            enVentanaPropia = true,
                            onPrepararSeleccion = ::desbloquearSiHaceFalta,
                            onRutaAbierta = { rutaIniciada = true },
                            onAbrirCatalogo = { abrirGazoSmart("catalogo") },
                            onConfigurarVehiculo = { abrirGazoSmart("configurar-vehiculo") }
                        )
                    }
                    errorCarga -> Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No se pudo abrir el catálogo.")
                        Button(onClick = { intento++ }) { Text("Reintentar") }
                        Button(onClick = ::finish) { Text("Cerrar") }
                    }
                    else -> CircularProgressIndicator()
                }
            }
        }
    }

    private fun abrirGazoSmart(pantalla: String) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                .putExtra(MainActivity.ACCESO_RAPIDO, pantalla)
        )
        finish()
    }

    private suspend fun desbloquearSiHaceFalta(): Boolean {
        val candado = getSystemService(KeyguardManager::class.java) ?: return true
        if (!candado.isKeyguardLocked) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return suspendCancellableCoroutine { espera ->
                candado.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        if (espera.isActive) espera.resume(true)
                    }

                    override fun onDismissCancelled() {
                        if (espera.isActive) espera.resume(false)
                    }

                    override fun onDismissError() {
                        if (espera.isActive) espera.resume(false)
                    }
                })
            }
        }
        return desbloquearLegacy(candado)
    }

    @Suppress("DEPRECATION")
    private suspend fun desbloquearLegacy(candado: KeyguardManager): Boolean {
        if (candado.isKeyguardSecure) {
            val confirmar = candado.createConfirmDeviceCredentialIntent(
                "Desbloquea el teléfono", "Confirma tu identidad para iniciar la ruta."
            ) ?: return false
            val espera = CompletableDeferred<Boolean>()
            confirmacionLegacy = espera
            try {
                confirmarCredenciales.launch(confirmar)
                if (!espera.await()) return false
            } finally {
                confirmacionLegacy = null
            }
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
        return true
    }
}

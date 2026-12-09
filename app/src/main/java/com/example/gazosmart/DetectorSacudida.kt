package com.example.gazosmart

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.sqrt

private const val UMBRAL_FUERZA_G = 2.25f
private const val VENTANA_SACUDIDAS_MS = 750L
private const val ENFRIAMIENTO_ENTRE_ACTIVACIONES_MS = 1600L
private const val SACUDIDAS_REQUERIDAS = 2

@Composable
fun DetectorSacudidaActivo(
    habilitado: Boolean = true,
    onSacudida: () -> Unit
) {
    val contexto = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val callbackActual by rememberUpdatedState(onSacudida)

    DisposableEffect(contexto, lifecycleOwner, habilitado) {
        if (!habilitado) {
            return@DisposableEffect onDispose { }
        }

        val sensorManager = contexto.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val acelerometro = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || acelerometro == null) {
            return@DisposableEffect onDispose { }
        }

        var conteoSacudidas = 0
        var primerMovimientoMs = 0L
        var ultimaActivacionMs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val valores = event?.values ?: return
                if (valores.size < 3) return

                val gx = valores[0] / SensorManager.GRAVITY_EARTH
                val gy = valores[1] / SensorManager.GRAVITY_EARTH
                val gz = valores[2] / SensorManager.GRAVITY_EARTH
                val fuerzaG = sqrt(gx * gx + gy * gy + gz * gz)

                if (fuerzaG >= UMBRAL_FUERZA_G) {
                    val ahora = System.currentTimeMillis()
                    if (ahora - ultimaActivacionMs < ENFRIAMIENTO_ENTRE_ACTIVACIONES_MS) {
                        return
                    }
                    if (primerMovimientoMs == 0L || ahora - primerMovimientoMs > VENTANA_SACUDIDAS_MS) {
                        primerMovimientoMs = ahora
                        conteoSacudidas = 1
                    } else {
                        conteoSacudidas++
                    }

                    if (conteoSacudidas >= SACUDIDAS_REQUERIDAS) {
                        conteoSacudidas = 0
                        primerMovimientoMs = 0L
                        ultimaActivacionMs = ahora
                        callbackActual()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        var registrado = false
        fun registrar() {
            if (!registrado) {
                registrado = sensorManager.registerListener(
                    listener,
                    acelerometro,
                    SensorManager.SENSOR_DELAY_UI
                )
            }
        }

        fun desregistrar() {
            if (registrado) {
                sensorManager.unregisterListener(listener)
                registrado = false
            }
        }

        val observer = LifecycleEventObserver { _, evento ->
            when (evento) {
                Lifecycle.Event.ON_RESUME -> registrar()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> desregistrar()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registrar()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            desregistrar()
        }
    }
}

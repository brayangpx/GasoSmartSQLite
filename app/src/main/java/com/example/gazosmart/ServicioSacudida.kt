package com.example.gazosmart

import android.app.NotificationChannel
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class ServicioSacudida : Service() {
    private var detector: SensorEventListener? = null
    private var bloqueoCpu: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == DETENER) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (detector != null) return START_STICKY

        startForeground(ID_NOTIFICACION, crearNotificacion())
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val sensores = getSystemService(SensorManager::class.java)
        val acelerometro = sensores?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
            ?: sensores?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensores == null || acelerometro == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        detector = registrarDetectorSacudida(sensores, acelerometro, ::abrirBusqueda)
        if (detector == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!acelerometro.isWakeUpSensor) {
            // Los acelerómetros sin wake-up dejan de entregar eventos si la CPU se suspende.
            val energia = getSystemService(PowerManager::class.java)
            bloqueoCpu = energia?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:sacudida")
            bloqueoCpu?.acquire()
        }
        servicioActivo.value = true
        return START_STICKY
    }

    override fun onDestroy() {
        detector?.let { getSystemService(SensorManager::class.java)?.unregisterListener(it) }
        bloqueoCpu?.takeIf { it.isHeld }?.release()
        servicioActivo.value = false
        super.onDestroy()
    }

    private fun abrirBusqueda() {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        try {
            startActivity(intentBusquedaRapida(this))
        } catch (e: ActivityNotFoundException) {
            Log.w("ServicioSacudida", "No se pudo abrir la búsqueda rápida", e)
        } catch (e: SecurityException) {
            Log.w("ServicioSacudida", "Android bloqueó la apertura de la búsqueda rápida", e)
        }
    }

    private fun crearNotificacion(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CANAL, "Gesto de búsqueda rápida", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val abrir = PendingIntent.getActivity(
            this, 0, intentBusquedaRapida(this), PendingIntent.FLAG_IMMUTABLE
        )
        val desactivar = PendingIntent.getService(
            this,
            0,
            Intent(this, ServicioSacudida::class.java).setAction(DETENER),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle("Gesto de GazoSmart activo")
            .setContentText("Sacude el teléfono o toca aquí para abrir la búsqueda rápida.")
            .setContentIntent(abrir)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Desactivar", desactivar)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val CANAL = "gesto_busqueda_rapida"
        private const val ID_NOTIFICACION = 1
        private const val DETENER = "com.example.gazosmart.DETENER_SACUDIDA"
        private val servicioActivo = MutableStateFlow(false)
        val activo = servicioActivo.asStateFlow()
    }
}

internal fun intentBusquedaRapida(contexto: Context): Intent =
    Intent(contexto, BusquedaRapidaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

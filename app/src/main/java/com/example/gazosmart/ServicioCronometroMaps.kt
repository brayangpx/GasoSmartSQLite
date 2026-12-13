package com.example.gazosmart

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.Chronometer
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.gazosmart.data.GasoSmartDatabase
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.VisitaGasolinera
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal class ServicioCronometroMaps : Service() {
    private data class Destino(val usuarioID: Int, val gasolineraID: Int, val nombre: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repositorio by lazy {
        GasolineraRepository(GasoSmartDatabase.obtener(applicationContext), applicationContext)
    }
    private val ventanas by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var ventana: View? = null
    private var consulta: Job? = null
    private var destino: Destino? = null
    private var visitaActiva: VisitaGasolinera? = null
    private var fase: FaseVisita? = null
    private var datosCargados = false
    private var guardando = false
    private var cerrarAlGuardar = false
    private var minimizado = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == CERRAR) {
            if (!guardando) stopSelf(startId)
            else cerrarAlGuardar = true
            return START_NOT_STICKY
        }
        if (intent?.action == MINIMIZAR) {
            cambiarTamano(true)
            return START_NOT_STICKY
        }

        val usuarioID = intent?.getIntExtra(USUARIO, 0) ?: 0
        val gasolineraID = intent?.getIntExtra(ESTACION, 0) ?: 0
        val nombre = intent?.getStringExtra(NOMBRE).orEmpty()
        val anterior = destino
        if (anterior?.usuarioID == usuarioID && anterior.gasolineraID == gasolineraID &&
            visitaActiva?.gasolineraID == gasolineraID
        ) {
            return START_NOT_STICKY
        }
        startForeground(ID_NOTIFICACION, crearNotificacion(nombre))
        if (usuarioID == 0 || gasolineraID == 0 || !mostrarSobreMaps(this) || !Settings.canDrawOverlays(this)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        consulta?.cancel()
        destino = Destino(usuarioID, gasolineraID, nombre)
        visitaActiva = null
        fase = null
        datosCargados = false
        if (ventana == null && !mostrarVentana()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (minimizado) cambiarTamano(false)
        actualizarVentana()
        consulta = scope.launch {
            combine(
                repositorio.observarUsuarioActivo(),
                repositorio.observarVisitaActiva(usuarioID),
                ServicioVisitaAutomatica.estado
            ) { perfil, visita, seguimiento -> Triple(perfil, visita, seguimiento) }
                .catch { error ->
                    Log.e(TAG, "No se pudo recuperar la visita", error)
                    Toast.makeText(this@ServicioCronometroMaps, "No se pudo abrir el cronómetro", Toast.LENGTH_SHORT).show()
                    stopSelf()
                }
                .collect { (perfil, visita, seguimiento) ->
                    val mostrada = visitaActiva
                    if (perfil != usuarioID || (mostrada?.gasolineraID == gasolineraID && visita?.id != mostrada.id)) {
                        stopSelf()
                        return@collect
                    }
                    visitaActiva = visita
                    fase = seguimiento?.takeIf { it.usuarioID == usuarioID && it.gasolineraID == gasolineraID }?.fase
                    datosCargados = true
                    actualizarVentana()
                }
        }
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private fun mostrarVentana(): Boolean {
        val vista = LayoutInflater.from(this).inflate(R.layout.cronometro_maps, null)
        val tipoVentana = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val densidad = resources.displayMetrics.density
        val parametros = WindowManager.LayoutParams(
            (ANCHO_EXPANDIDO_DP * densidad).roundToInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            tipoVentana,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = (12 * densidad).roundToInt()
            y = (136 * densidad).roundToInt()
        }
        vista.findViewById<View>(R.id.cerrar_cronometro_maps).setOnClickListener {
            if (!guardando) stopSelf()
        }
        vista.findViewById<View>(R.id.minimizar_cronometro_maps).setOnClickListener { cambiarTamano(true) }
        vista.findViewById<View>(R.id.restaurar_cronometro_maps).setOnClickListener { cambiarTamano(false) }
        vista.findViewById<Button>(R.id.accion_cronometro_maps).setOnClickListener { cambiarVisita() }
        return try {
            ventanas.addView(vista, parametros)
            ventana = vista
            ventanaMostrada = true
            true
        } catch (error: RuntimeException) {
            Log.w(TAG, "No se pudo mostrar el cronómetro sobre el mapa", error)
            false
        }
    }

    private fun cambiarTamano(minimizar: Boolean) {
        val vista = ventana ?: return
        if (minimizado == minimizar) return
        val parametros = vista.layoutParams as WindowManager.LayoutParams
        val anchoDp = if (minimizar) ANCHO_MINIMIZADO_DP else ANCHO_EXPANDIDO_DP
        parametros.width = (anchoDp * resources.displayMetrics.density).roundToInt()
        ventanas.updateViewLayout(vista, parametros)
        minimizado = minimizar
        vista.findViewById<View>(R.id.contenido_cronometro_maps).isVisible = !minimizar
        vista.findViewById<View>(R.id.restaurar_cronometro_maps).isVisible = minimizar
    }

    private fun actualizarVentana() {
        val vista = ventana ?: return
        val elegido = destino ?: return
        val visita = visitaActiva
        val otraEstacion = visita != null && visita.gasolineraID != elegido.gasolineraID

        vista.findViewById<TextView>(R.id.estacion_cronometro_maps).text = elegido.nombre
        vista.findViewById<TextView>(R.id.estado_cronometro_maps).setText(
            when (fase) {
                FaseVisita.BUSCANDO -> R.string.buscando_llegada_maps
                FaseVisita.EN_ESTACION -> R.string.buscando_salida_maps
                FaseVisita.OTRA_VISITA -> R.string.otra_visita_cronometro_maps
                FaseVisita.SIN_GPS -> R.string.esperando_gps_maps
                FaseVisita.ERROR, null -> R.string.registro_manual_maps
            }
        )
        vista.findViewById<View>(R.id.cerrar_cronometro_maps).isEnabled = !guardando
        vista.findViewById<Button>(R.id.accion_cronometro_maps).apply {
            setText(
                when {
                    otraEstacion -> R.string.otra_visita_cronometro_maps
                    visita != null -> R.string.sali_cronometro_maps
                    else -> R.string.llegue_cronometro_maps
                }
            )
            isEnabled = datosCargados && !guardando && !otraEstacion
        }
        vista.findViewById<Chronometer>(R.id.tiempo_cronometro_maps).apply {
            if (visita != null && !otraEstacion) {
                base = SystemClock.elapsedRealtime() - visita.duracionMs(System.currentTimeMillis())
                isVisible = true
                start()
            } else {
                stop()
                isVisible = false
            }
        }
    }

    private fun cambiarVisita() {
        val elegido = destino ?: return
        val visita = visitaActiva
        if (!datosCargados || guardando || (visita != null && visita.gasolineraID != elegido.gasolineraID)) return

        val momento = System.currentTimeMillis()
        guardando = true
        actualizarVentana()
        scope.launch {
            try {
                if (visita == null) {
                    repositorio.iniciarVisita(elegido.usuarioID, elegido.gasolineraID, momento)
                } else {
                    repositorio.finalizarVisita(elegido.usuarioID, visita.id, momento)
                    val tiempo = formatoTiempoEstacion(visita.duracionMs(momento))
                    Toast.makeText(this@ServicioCronometroMaps, "Visita guardada · $tiempo en la estación", Toast.LENGTH_SHORT).show()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                Toast.makeText(this@ServicioCronometroMaps, error.message ?: "Revisa la visita", Toast.LENGTH_SHORT).show()
            } catch (error: Exception) {
                Log.e(TAG, "No se pudo guardar la visita", error)
                Toast.makeText(this@ServicioCronometroMaps, "No se pudo guardar la visita", Toast.LENGTH_SHORT).show()
            } finally {
                guardando = false
                if (cerrarAlGuardar) stopSelf() else actualizarVentana()
            }
        }
    }

    private fun crearNotificacion(nombre: String): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CANAL, getString(R.string.cronometro_maps), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val cerrar = PendingIntent.getService(
            this, 0, Intent(this, ServicioCronometroMaps::class.java).setAction(CERRAR),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle(getString(R.string.cronometro_maps))
            .setContentText(nombre)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.cerrar_cronometro_maps), cerrar)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        ventana?.let {
            it.findViewById<Chronometer>(R.id.tiempo_cronometro_maps).stop()
            if (it.isAttachedToWindow) ventanas.removeView(it)
        }
        ventana = null
        ventanaMostrada = false
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CronometroMaps"
        private const val CANAL = "cronometro_maps"
        private const val ID_NOTIFICACION = 2
        private const val ANCHO_EXPANDIDO_DP = 216
        private const val ANCHO_MINIMIZADO_DP = 136
        private const val CERRAR = "com.example.gazosmart.CERRAR_CRONOMETRO_MAPS"
        private const val MINIMIZAR = "com.example.gazosmart.MINIMIZAR_CRONOMETRO_MAPS"
        private const val USUARIO = "usuarioID"
        private const val ESTACION = "gasolineraID"
        private const val NOMBRE = "nombreGasolinera"
        private var ventanaMostrada = false

        private fun preferencias(contexto: Context) =
            contexto.getSharedPreferences("cronometro_maps", Context.MODE_PRIVATE)

        fun mostrarSobreMaps(contexto: Context): Boolean =
            preferencias(contexto).getBoolean("mostrar_ventana", false)

        fun guardarMostrarSobreMaps(contexto: Context, mostrar: Boolean) {
            preferencias(contexto).edit().putBoolean("mostrar_ventana", mostrar).apply()
            if (!mostrar && ventanaMostrada) cerrar(contexto)
        }

        fun abrir(contexto: Context, usuarioID: Int, gasolinera: Gasolinera): Boolean {
            if (!mostrarSobreMaps(contexto) || !Settings.canDrawOverlays(contexto)) return false
            val intent = Intent(contexto, ServicioCronometroMaps::class.java)
                .putExtra(USUARIO, usuarioID)
                .putExtra(ESTACION, gasolinera.id)
                .putExtra(NOMBRE, gasolinera.nombre)
            return runCatching { ContextCompat.startForegroundService(contexto, intent) }
                .onFailure { Log.w(TAG, "No se pudo iniciar el cronómetro", it) }
                .isSuccess
        }

        fun cerrar(contexto: Context) {
            val intent = Intent(contexto, ServicioCronometroMaps::class.java).setAction(CERRAR)
            runCatching { contexto.startService(intent) }
                .onFailure { Log.w(TAG, "No se pudo cerrar el cronómetro", it) }
        }

        fun minimizarSiVisible(contexto: Context) {
            if (!ventanaMostrada) return
            val intent = Intent(contexto, ServicioCronometroMaps::class.java).setAction(MINIMIZAR)
            runCatching { contexto.startService(intent) }
                .onFailure { Log.w(TAG, "No se pudo minimizar el cronómetro", it) }
        }
    }
}

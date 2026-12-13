package com.example.gazosmart

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

internal enum class FaseVisita { BUSCANDO, EN_ESTACION, OTRA_VISITA, SIN_GPS, ERROR }

internal data class EstadoVisitaAutomatica(
    val usuarioID: Int,
    val gasolineraID: Int,
    val fase: FaseVisita
)

internal class ServicioVisitaAutomatica : Service(), LocationListener {
    private data class Destino(val usuarioID: Int, val gasolinera: Gasolinera)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val gps by lazy { getSystemService(LocationManager::class.java) }
    private val repositorio by lazy {
        GasolineraRepository(GasoSmartDatabase.obtener(applicationContext), applicationContext)
    }
    private var detector = DetectorVisita()
    private var destino: Destino? = null
    private var visita: VisitaGasolinera? = null
    private var observacion: Job? = null
    private var guardando = false
    private var listo = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == DETENER) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val usuarioID = intent?.getIntExtra(USUARIO, 0) ?: 0
        val gasolineraID = intent?.getIntExtra(ESTACION, 0) ?: 0
        if (intent?.action == CANCELAR_RUTA) {
            val seguimiento = estado.value
            if (seguimiento?.usuarioID == usuarioID && seguimiento.gasolineraID == gasolineraID && visita == null) {
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }
        val actual = destino
        if (actual?.usuarioID == usuarioID && (actual.gasolinera.id == gasolineraID ||
                visita?.gasolineraID == actual.gasolinera.id)
        ) {
            return START_NOT_STICKY
        }
        if (!tieneUbicacionPrecisa(this) || usuarioID <= 0 || gasolineraID <= 0) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        try {
            ServiceCompat.startForeground(
                this, NOTIFICACION, notificacion(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            )
        } catch (error: SecurityException) {
            Log.w(TAG, "Android no permitió iniciar el seguimiento", error)
            estadoMutable.value = EstadoVisitaAutomatica(usuarioID, gasolineraID, FaseVisita.ERROR)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        observacion?.cancel()
        gps?.removeUpdates(this)
        detector = DetectorVisita()
        listo = false
        visita = null
        destino = null
        estadoMutable.value = EstadoVisitaAutomatica(usuarioID, gasolineraID, FaseVisita.BUSCANDO)
        observacion = scope.launch {
            val gasolinera = try {
                repositorio.buscarGasolinera(gasolineraID)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e(TAG, "No se pudo leer la gasolinera del recorrido", error)
                null
            }
            if (gasolinera == null || !validarCoordenadas(gasolinera.latitud, gasolinera.longitud)) {
                estadoMutable.value = EstadoVisitaAutomatica(usuarioID, gasolineraID, FaseVisita.ERROR)
                stopSelfResult(startId)
                return@launch
            }
            val elegido = Destino(usuarioID, gasolinera)
            destino = elegido
            if (!solicitarLecturas()) {
                publicar(FaseVisita.ERROR)
                stopSelfResult(startId)
                return@launch
            }
            repositorio.observarUsuarioActivo()
                .combine(repositorio.observarVisitaActiva(usuarioID)) { perfil, visitaActiva -> perfil to visitaActiva }
                .catch { error ->
                    Log.e(TAG, "No se pudo leer el estado de la visita", error)
                    publicar(FaseVisita.ERROR)
                    stopSelf()
                }
                .collect { (perfil, actualizada) ->
                    if (perfil != elegido.usuarioID || (visita?.gasolineraID == gasolineraID && actualizada == null)) {
                        stopSelf()
                        return@collect
                    }
                    listo = true
                    visita = actualizada
                    publicarFase()
                }
        }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun solicitarLecturas(): Boolean {
        val ubicacion = gps ?: return false
        return runCatching {
            ubicacion.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2_000L, 0f, this, Looper.getMainLooper())
        }.onFailure { Log.w(TAG, "No se pudo activar el GPS", it) }.isSuccess
    }

    override fun onLocationChanged(ubicacion: Location) {
        val elegido = destino ?: return
        val anterior = visita
        if (!listo || guardando || (anterior != null && anterior.gasolineraID != elegido.gasolinera.id)) return
        val estacion = elegido.gasolinera
        val latitud = estacion.latitud ?: return
        val longitud = estacion.longitud ?: return
        val lecturaMs = ubicacion.elapsedRealtimeNanos / 1_000_000
        if (!ubicacion.hasAccuracy() || SystemClock.elapsedRealtime() - lecturaMs !in 0L..8_000L) return
        val distancia = distanciaKm(ubicacion.latitude, ubicacion.longitude, latitud, longitud) * 1000
        val marca = detector.registrar(
            MuestraVisita(distancia, ubicacion.accuracy, lecturaMs, ubicacion.time),
            visitaEnCurso = anterior != null
        ) ?: return

        guardando = true
        scope.launch {
            try {
                if (anterior == null) {
                    repositorio.iniciarVisita(elegido.usuarioID, estacion.id, marca)
                } else {
                    repositorio.finalizarVisita(elegido.usuarioID, anterior.id, marca)
                    val tiempo = formatoTiempoEstacion(anterior.duracionMs(marca))
                    Toast.makeText(this@ServicioVisitaAutomatica, "Visita guardada · $tiempo en la estación", Toast.LENGTH_SHORT).show()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "La visita cambió durante el registro automático", error)
            } catch (error: Exception) {
                Log.e(TAG, "No se pudo guardar la visita automática", error)
                publicar(FaseVisita.ERROR)
            } finally {
                guardando = false
            }
        }
    }

    override fun onProviderEnabled(provider: String) = publicarFase()
    override fun onProviderDisabled(provider: String) {
        detector = DetectorVisita()
        publicarFase()
    }

    private fun publicarFase() {
        val actual = destino ?: return
        publicar(
            when {
                gps?.isProviderEnabled(LocationManager.GPS_PROVIDER) != true -> FaseVisita.SIN_GPS
                visita == null -> FaseVisita.BUSCANDO
                visita?.gasolineraID == actual.gasolinera.id -> FaseVisita.EN_ESTACION
                else -> FaseVisita.OTRA_VISITA
            }
        )
    }

    private fun publicar(fase: FaseVisita) {
        val actual = destino ?: return
        estadoMutable.value = EstadoVisitaAutomatica(actual.usuarioID, actual.gasolinera.id, fase)
    }

    private fun notificacion(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CANAL, "Detección de visitas", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val abrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val detener = PendingIntent.getService(
            this, 0, Intent(this, ServicioVisitaAutomatica::class.java).setAction(DETENER),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Detección de visita activa")
            .setContentText("GazoSmart usa el GPS para registrar llegada y salida.")
            .setContentIntent(abrir)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Detener", detener)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        gps?.removeUpdates(this)
        if (estadoMutable.value?.fase != FaseVisita.ERROR) estadoMutable.value = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "VisitaAutomatica"
        private const val CANAL = "visita_por_gps"
        private const val NOTIFICACION = 3
        private const val DETENER = "com.example.gazosmart.DETENER_VISITA_AUTOMATICA"
        private const val CANCELAR_RUTA = "com.example.gazosmart.CANCELAR_RUTA"
        private const val USUARIO = "usuario"
        private const val ESTACION = "estacion"
        private val estadoMutable = MutableStateFlow<EstadoVisitaAutomatica?>(null)
        val estado = estadoMutable.asStateFlow()

        fun iniciar(contexto: Context, usuarioID: Int, gasolineraID: Int): Boolean {
            if (!tieneUbicacionPrecisa(contexto)) return false
            val intent = Intent(contexto, ServicioVisitaAutomatica::class.java)
                .putExtra(USUARIO, usuarioID)
                .putExtra(ESTACION, gasolineraID)
            return runCatching { ContextCompat.startForegroundService(contexto, intent) }
                .onFailure {
                    estadoMutable.value = EstadoVisitaAutomatica(usuarioID, gasolineraID, FaseVisita.ERROR)
                    Log.w(TAG, "No se pudo iniciar la detección", it)
                }
                .isSuccess
        }

        fun cancelarRuta(contexto: Context, usuarioID: Int, gasolineraID: Int) {
            val intent = Intent(contexto, ServicioVisitaAutomatica::class.java)
                .setAction(CANCELAR_RUTA)
                .putExtra(USUARIO, usuarioID)
                .putExtra(ESTACION, gasolineraID)
            runCatching { contexto.startService(intent) }
                .onFailure { Log.w(TAG, "No se pudo cancelar la detección", it) }
        }
    }
}

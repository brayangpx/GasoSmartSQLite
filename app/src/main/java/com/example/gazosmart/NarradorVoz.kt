package com.example.gazosmart

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
import com.example.gazosmart.model.Vehiculo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

fun precioEnPalabras(precio: Double): String {
    val totalCentavos = (precio * 100.0).roundToInt()
    val pesos = totalCentavos / 100
    val centavos = totalCentavos % 100
    return if (centavos == 0) {
        "$pesos pesos"
    } else {
        "$pesos pesos con $centavos centavos"
    }
}

internal fun dividirTextoParaVoz(texto: String, maxLargo: Int = 165): List<String> {
    val limpio = texto.trim().replace(Regex("\\s+"), " ")
    if (limpio.isEmpty()) return emptyList()
    if (limpio.length <= maxLargo) return listOf(limpio)

    val resultado = mutableListOf<String>()
    val oraciones = limpio.split(Regex("(?<=[.!?])\\s+"))
    var actual = StringBuilder()

    fun vaciarActual() {
        if (actual.isNotEmpty()) {
            resultado.add(actual.toString().trim())
            actual = StringBuilder()
        }
    }

    for (oracion in oraciones) {
        if (oracion.length <= maxLargo) {
            if (actual.isEmpty()) {
                actual.append(oracion)
            } else if (actual.length + 1 + oracion.length <= maxLargo) {
                actual.append(' ').append(oracion)
            } else {
                vaciarActual()
                actual.append(oracion)
            }
        } else {
            vaciarActual()
            val palabras = oracion.split(' ')
            for (palabra in palabras) {
                if (actual.isEmpty()) {
                    actual.append(palabra)
                } else if (actual.length + 1 + palabra.length <= maxLargo) {
                    actual.append(' ').append(palabra)
                } else {
                    vaciarActual()
                    actual.append(palabra)
                }
            }
            vaciarActual()
        }
    }
    vaciarActual()
    return resultado.filter { it.isNotBlank() }
}

fun armarPlaticaGasolinera(
    gasolinera: Gasolinera,
    combustiblePreferido: String = "Regular",
    distanciaKm: Double? = null,
    vehiculoActivo: Vehiculo? = null,
    evaluaciones: List<EvaluacionServicio> = emptyList(),
    reporteReciente: ReporteSaturacion? = null
): String {
    val frases = mutableListOf<String>()

    val marcaTexto = if (gasolinera.marca.isNotBlank() &&
        !gasolinera.nombre.contains(gasolinera.marca, ignoreCase = true)
    ) {
        " de marca ${gasolinera.marca}"
    } else {
        ""
    }
    val origenTexto = if (gasolinera.esDeApi) {
        "información oficial verificada"
    } else {
        "registrada manualmente, información no verificada"
    }
    frases.add("Estación ${gasolinera.nombre}$marcaTexto, $origenTexto.")

    if (distanciaKm != null && distanciaKm.isFinite()) {
        val distRedondeada = String.format(Locale.US, "%.1f", distanciaKm)
        frases.add("Se encuentra a $distRedondeada kilómetros de tu ubicación.")
    } else if (gasolinera.municipio.isNotBlank()) {
        val ubicacion = if (gasolinera.direccion.isNotBlank()) {
            "en ${gasolinera.direccion}, ${gasolinera.municipio}"
        } else {
            "en ${gasolinera.municipio}"
        }
        frases.add("Ubicada $ubicacion.")
    }

    val precioPreferido = precioCombustible(gasolinera, combustiblePreferido)
    val otrosCombustibles = listOf("Regular", "Premium", "Diésel").filter { it != combustiblePreferido }
    val listaPrecios = mutableListOf<String>()

    if (precioPreferido != null) {
        listaPrecios.add("Tu combustible habitual, $combustiblePreferido, cuesta ${precioEnPalabras(precioPreferido)} por litro")
    }
    for (otro in otrosCombustibles) {
        val p = precioCombustible(gasolinera, otro)
        if (p != null) {
            listaPrecios.add("$otro a ${precioEnPalabras(p)}")
        }
    }

    if (listaPrecios.isEmpty()) {
        frases.add("Por el momento no tiene precios confirmados.")
    } else {
        frases.add(listaPrecios.joinToString(", ") + ".")
    }

    val distParaCalculo = distanciaKm ?: gasolinera.distanciaDesvioIdaKm
    val traslado = estimarTraslado(
        distanciaIdaKm = distParaCalculo,
        rendimientoKmPorLitro = vehiculoActivo?.rendimientoKmPorLitro,
        precioPorLitro = precioPreferido ?: gasolinera.precioRegular ?: gasolinera.precioPremium ?: gasolinera.precioDiesel
    )
    if (traslado != null && vehiculoActivo != null) {
        val litrosTxt = String.format(Locale.US, "%.2f", traslado.litrosEstimados)
        val costoTxt = traslado.costoEstimadoMxn?.let { "aproximadamente ${precioEnPalabras(it)}" }
        if (costoTxt != null) {
            frases.add("Con tu vehículo ${vehiculoActivo.nombre}, llegar consumirá cerca de $litrosTxt litros, es decir, $costoTxt.")
        } else {
            frases.add("Con tu vehículo ${vehiculoActivo.nombre}, llegar consumirá cerca de $litrosTxt litros.")
        }
    }

    if (reporteReciente != null && esReporteReciente(reporteReciente.fechaHora)) {
        if (reporteReciente.esperaMinutos == 0) {
            frases.add("Un reporte reciente indica que no hay fila de espera.")
        } else {
            frases.add(
                "Hay un reporte reciente con ${reporteReciente.vehiculosEnEspera} vehículos formados " +
                    "y unos ${reporteReciente.esperaMinutos} minutos de espera."
            )
        }
    }

    val notasEstacion = evaluaciones.filter { it.gasolineraID == gasolinera.id }
    if (notasEstacion.isNotEmpty()) {
        val promedio = notasEstacion.map(::promedioEvaluacion).average()
        val promTexto = String.format(Locale.US, "%.1f", promedio)
        frases.add("Los conductores la califican con $promTexto de 5 estrellas en servicio.")
    }

    return frases.joinToString(" ")
}

fun armarPlaticaRutaRapida(
    recomendacion: RecomendacionUbicacion,
    combustible: String,
    prioridad: String,
    vehiculoActivo: Vehiculo?
): String {
    val g = recomendacion.gasolinera
    val criterioHablado = if (prioridad == "Menor distancia") "más cercana" else "de menor precio cercana"
    val distTxt = String.format(Locale.US, "%.1f", recomendacion.distanciaKm)
    val base = StringBuilder(
        "Te llevo a la estación $criterioHablado: ${g.nombre}, a $distTxt kilómetros. " +
            "La gasolina $combustible está en ${precioEnPalabras(recomendacion.precioLitro)} por litro."
    )
    if (!g.esDeApi) {
        base.append(" Toma en cuenta que es un registro manual no verificado.")
    }
    val traslado = estimarTraslado(
        distanciaIdaKm = recomendacion.distanciaKm,
        rendimientoKmPorLitro = vehiculoActivo?.rendimientoKmPorLitro,
        precioPorLitro = recomendacion.precioLitro
    )
    if (traslado?.costoEstimadoMxn != null && vehiculoActivo != null) {
        base.append(" Gastarás cerca de ${precioEnPalabras(traslado.costoEstimadoMxn)} en llegar con ${vehiculoActivo.nombre}.")
    }
    return base.toString()
}

class NarradorVoz(contexto: Context) {
    private val appContext = contexto.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scopeAudio = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var motor: TextToSpeech? = null
    private var inicializacionTerminada = false
    private var espanolNativoDisponible = false
    private var textoPendiente: Pair<String, Int?>? = null

    private var jobMediaPlayer: Job? = null
    private var reproductorActivo: MediaPlayer? = null
    private var vigilanteInicioTts: Runnable? = null

    var hablando by mutableStateOf(false)
        private set

    var estacionHablandoId by mutableStateOf<Int?>(null)
        private set

    init {
        iniciarMotorNativo()
    }

    private fun iniciarMotorNativo() {
        var instanciaCreada: TextToSpeech? = null
        val listener = TextToSpeech.OnInitListener { estado ->
            mainHandler.post {
                val tts = instanciaCreada ?: motor
                if (estado == TextToSpeech.SUCCESS && tts != null) {
                    espanolNativoDisponible = configurarTtsEspanol(tts)
                } else {
                    espanolNativoDisponible = false
                }
                inicializacionTerminada = true
                textoPendiente?.let { (texto, idEstacion) ->
                    textoPendiente = null
                    hablar(texto, idEstacion)
                }
            }
        }
        instanciaCreada = runCatching { TextToSpeech(appContext, listener) }.getOrNull()
        motor = instanciaCreada
        if (instanciaCreada == null) {
            inicializacionTerminada = true
            espanolNativoDisponible = false
        }
    }

    private fun configurarTtsEspanol(tts: TextToSpeech): Boolean {
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )

        // Solo aceptamos idiomas españoles realmente instalados con datos de voz presentes
        val idiomasEspanol = listOf(
            Locale.forLanguageTag("es-MX"),
            Locale.forLanguageTag("es-US"),
            Locale.forLanguageTag("es-419"),
            Locale.forLanguageTag("es-ES"),
            Locale.forLanguageTag("es")
        )
        var encontrado = false
        for (idioma in idiomasEspanol) {
            val disponibilidad = tts.isLanguageAvailable(idioma)
            if (disponibilidad >= TextToSpeech.LANG_AVAILABLE) {
                val resultado = tts.setLanguage(idioma)
                if (resultado >= TextToSpeech.LANG_AVAILABLE && tts.voice != null) {
                    encontrado = true
                    break
                }
            }
        }

        if (!encontrado) {
            return false
        }

        tts.setSpeechRate(0.98f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post {
                    cancelarVigilanteTts()
                    hablando = true
                }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    cancelarVigilanteTts()
                    hablando = false
                    estacionHablandoId = null
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    cancelarVigilanteTts()
                    espanolNativoDisponible = false
                }
            }
        })
        return true
    }

    private fun cancelarVigilanteTts() {
        vigilanteInicioTts?.let { mainHandler.removeCallbacks(it) }
        vigilanteInicioTts = null
    }

    private fun avisarSiVolumenEnCero() {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val volumenActual = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (volumenActual == 0) {
            Toast.makeText(
                appContext,
                "Sube el volumen multimedia de tu teléfono para escuchar la voz.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun hablar(texto: String, gasolineraId: Int? = null) {
        if (texto.isBlank()) return
        detenerInterno(conservarDestino = true)
        avisarSiVolumenEnCero()
        estacionHablandoId = gasolineraId

        if (!inicializacionTerminada) {
            textoPendiente = texto to gasolineraId
            hablando = true
            return
        }

        val tts = motor
        if (espanolNativoDisponible && tts != null) {
            val params = Bundle().apply {
                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            }
            hablando = true
            // Si el motor nativo del teléfono no empieza a emitir audio en 850 ms, entra el respaldo MediaPlayer
            val vigilante = Runnable {
                Log.w("GazoSmartTTS", "TTS nativo no inició a tiempo; activando voz por MediaPlayer")
                espanolNativoDisponible = false
                runCatching { tts.stop() }
                reproducirConMediaPlayer(texto, gasolineraId)
            }
            vigilanteInicioTts = vigilante
            mainHandler.postDelayed(vigilante, 850L)

            val codigo = tts.speak(
                texto,
                TextToSpeech.QUEUE_FLUSH,
                params,
                "gazosmart_${System.currentTimeMillis()}"
            )
            if (codigo == TextToSpeech.ERROR) {
                cancelarVigilanteTts()
                espanolNativoDisponible = false
                reproducirConMediaPlayer(texto, gasolineraId)
            }
        } else {
            reproducirConMediaPlayer(texto, gasolineraId)
        }
    }

    private fun reproducirConMediaPlayer(texto: String, gasolineraId: Int?) {
        val fragmentos = dividirTextoParaVoz(texto)
        if (fragmentos.isEmpty()) return

        hablando = true
        estacionHablandoId = gasolineraId

        jobMediaPlayer = scopeAudio.launch {
            val carpetaCache = File(appContext.cacheDir, "voz_copiloto").apply { mkdirs() }
            val archivosTemporales = mutableListOf<File>()
            try {
                val descargados = coroutineScope {
                    fragmentos.mapIndexed { indice, fragmento ->
                        async(Dispatchers.IO) {
                            descargarFragmentoMp3(carpetaCache, fragmento, indice)
                        }
                    }.awaitAll()
                }

                val validos = descargados.filterNotNull()
                archivosTemporales.addAll(validos)

                if (validos.isEmpty()) {
                    hablando = false
                    estacionHablandoId = null
                    Toast.makeText(
                        appContext,
                        "No se pudo reproducir la voz. Revisa tu conexión a internet o instala voces en español en Ajustes > Texto a voz.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }

                for (archivoAudio in validos) {
                    reproducirArchivoMp3(archivoAudio)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("GazoSmartTTS", "Error reproduciendo audio de voz", e)
            } finally {
                detenerReproductorActivo()
                withContext(Dispatchers.IO) {
                    archivosTemporales.forEach { runCatching { it.delete() } }
                }
                if (jobMediaPlayer?.isCancelled != true) {
                    hablando = false
                    estacionHablandoId = null
                }
            }
        }
    }

    private fun descargarFragmentoMp3(carpeta: File, fragmento: String, indice: Int): File? {
        val codificado = URLEncoder.encode(fragmento, "UTF-8")
        val urlsRespaldo = listOf(
            "https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=es-MX&q=$codificado",
            "https://translate.googleapis.com/translate_tts?ie=UTF-8&client=gtx&tl=es&q=$codificado"
        )

        for (urlTexto in urlsRespaldo) {
            val destino = File(carpeta, "voz_${System.currentTimeMillis()}_$indice.mp3")
            val exito = runCatching {
                val conexion = (URL(urlTexto).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    requestMethod = "GET"
                    setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36"
                    )
                }
                try {
                    if (conexion.responseCode == HttpURLConnection.HTTP_OK) {
                        conexion.inputStream.use { entrada ->
                            destino.outputStream().use { salida ->
                                entrada.copyTo(salida)
                            }
                        }
                        destino.exists() && destino.length() > 150L
                    } else {
                        false
                    }
                } finally {
                    conexion.disconnect()
                }
            }.getOrDefault(false)

            if (exito) return destino
            runCatching { destino.delete() }
        }
        return null
    }

    private suspend fun reproducirArchivoMp3(archivo: File) {
        suspendCancellableCoroutine<Unit> { cont ->
            val player = MediaPlayer()
            reproductorActivo = player
            cont.invokeOnCancellation {
                runCatching {
                    if (player.isPlaying) player.stop()
                }
                runCatching { player.release() }
                if (reproductorActivo === player) reproductorActivo = null
            }

            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                player.setDataSource(archivo.absolutePath)
                player.setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (reproductorActivo === mp) reproductorActivo = null
                    if (cont.isActive) cont.resume(Unit)
                }
                player.setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (reproductorActivo === mp) reproductorActivo = null
                    if (cont.isActive) cont.resume(Unit)
                    true
                }
                player.prepare()
                player.start()
            } catch (_: Exception) {
                runCatching { player.release() }
                if (reproductorActivo === player) reproductorActivo = null
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    private fun detenerReproductorActivo() {
        val player = reproductorActivo
        reproductorActivo = null
        if (player != null) {
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
    }

    fun alternarPlaticaEstacion(texto: String, gasolineraId: Int) {
        if (hablando && estacionHablandoId == gasolineraId) {
            detener()
        } else {
            hablar(texto, gasolineraId)
        }
    }

    private fun detenerInterno(conservarDestino: Boolean) {
        textoPendiente = null
        cancelarVigilanteTts()
        jobMediaPlayer?.cancel()
        jobMediaPlayer = null
        detenerReproductorActivo()
        runCatching { motor?.stop() }
        if (!conservarDestino) {
            hablando = false
            estacionHablandoId = null
        }
    }

    fun detener() {
        detenerInterno(conservarDestino = false)
    }

    fun liberar() {
        detener()
        scopeAudio.cancel()
        runCatching { motor?.shutdown() }
        motor = null
    }
}

@Composable
fun rememberNarradorVoz(): NarradorVoz {
    val contexto = LocalContext.current
    val narrador = remember(contexto.applicationContext) { NarradorVoz(contexto) }
    DisposableEffect(narrador) {
        onDispose { narrador.liberar() }
    }
    return narrador
}

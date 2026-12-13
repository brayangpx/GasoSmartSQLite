package com.example.gazosmart

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

private const val CARPETA_FOTOS = "fotos_gasolineras"

fun crearArchivoFotoCamara(contexto: Context): Pair<String, Uri> {
    val directorio = File(contexto.filesDir, CARPETA_FOTOS).apply { mkdirs() }
    val archivo = File(directorio, "estacion_${UUID.randomUUID()}.jpg")
    val uri = FileProvider.getUriForFile(
        contexto,
        "${contexto.packageName}.fileprovider",
        archivo
    )
    return archivo.absolutePath to uri
}

suspend fun copiarFotoAlmacenamientoInterno(contexto: Context, uriOrigen: Uri): String? =
    withContext(Dispatchers.IO) {
        val directorio = File(contexto.filesDir, CARPETA_FOTOS)
        val destino = File(directorio, "estacion_${UUID.randomUUID()}.jpg")
        var copiaCompleta = false
        try {
            directorio.mkdirs()
            contexto.contentResolver.openInputStream(uriOrigen)?.use { entrada ->
                destino.outputStream().use { salida ->
                    entrada.copyTo(salida)
                }
            } ?: return@withContext null
            ensureActive()
            copiaCompleta = destino.length() > 0L
            if (copiaCompleta) destino.absolutePath else null
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } finally {
            if (!copiaCompleta) destino.delete()
        }
    }

suspend fun cargarFotoEstacion(ruta: String?, maxDimensionPx: Int = 1024): ImageBitmap? =
    withContext(Dispatchers.IO) {
        if (ruta.isNullOrBlank()) return@withContext null
        val archivo = File(ruta)
        if (!archivo.exists() || !archivo.canRead()) return@withContext null

        runCatching {
            val opcionesMedida = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(archivo.absolutePath, opcionesMedida)
            val ancho = opcionesMedida.outWidth
            val alto = opcionesMedida.outHeight
            if (ancho <= 0 || alto <= 0) return@runCatching null

            var escala = 1
            while (ancho / (escala * 2) >= maxDimensionPx || alto / (escala * 2) >= maxDimensionPx) {
                escala *= 2
            }

            val opcionesCarga = BitmapFactory.Options().apply { inSampleSize = escala }
            BitmapFactory.decodeFile(archivo.absolutePath, opcionesCarga)?.asImageBitmap()
        }.getOrNull()
    }

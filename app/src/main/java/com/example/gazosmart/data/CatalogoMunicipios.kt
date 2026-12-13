package com.example.gazosmart.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

internal data class MunicipioEstacion(val nombre: String, val entidad: String)

internal class CatalogoMunicipios(private val contexto: Context) {
    private val municipios by lazy {
        val porPermiso = mutableMapOf<String, MunicipioEstacion>()
        try {
            contexto.assets.open("municipios_cne.tsv").bufferedReader(Charsets.UTF_8).use { archivo ->
                for (linea in archivo.lineSequence()) {
                    if (!linea.startsWith("#") && !linea.startsWith("permiso\t")) {
                        val columnas = linea.split('\t')
                        if (columnas.size == 4) {
                            porPermiso[columnas[0]] = MunicipioEstacion(columnas[2], columnas[3])
                        }
                    }
                }
            }
        } catch (e: IOException) {
            Log.w("GazoSmart", "No se pudo leer el catálogo de municipios", e)
        }
        porPermiso
    }

    suspend fun cargar(): Map<String, MunicipioEstacion> = withContext(Dispatchers.IO) {
        municipios
    }
}

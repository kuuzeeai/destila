package com.kuuzeeai.destila

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Estado {
    data object Inicio : Estado
    data object Cargando : Estado
    data class Web(val url: String) : Estado
    data class Listo(val nombre: String, val texto: String, val original: Long) : Estado
    data class Error(val mensaje: String) : Estado
}

private const val MAXIMO = 30 * 1024 * 1024

class Modelo(app: Application) : AndroidViewModel(app) {
    var estado by mutableStateOf<Estado>(Estado.Inicio)
        private set
    private var tarea: Job? = null

    fun recibir(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        getApplication<Application>().getSystemService(android.app.NotificationManager::class.java).cancel(1)
        val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        if (uri != null) abrir(uri)
        else intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { t ->
            val url = ENLACE.find(t)?.value
            if (url != null) {
                tarea?.cancel()
                estado = Estado.Web(url)
            } else procesar { "conversacion" to t.toString().toByteArray() }
        }
    }

    fun pagina(html: String) = procesar { "conversacion" to html.toByteArray() }

    fun abrir(uri: Uri) = procesar {
        val cr = getApplication<Application>().contentResolver
        val nombre = cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "conversacion"
        val datos = cr.openInputStream(uri)!!.use { entrada ->
            val salida = java.io.ByteArrayOutputStream()
            val bloque = ByteArray(65536)
            while (true) {
                val n = entrada.read(bloque)
                if (n < 0) break
                salida.write(bloque, 0, n)
                require(salida.size() <= MAXIMO) { "El archivo pasa de 30 MB" }
            }
            salida.toByteArray()
        }
        nombre.substringBeforeLast('.') to datos
    }

    fun reiniciar() {
        tarea?.cancel()
        estado = Estado.Inicio
    }

    private fun procesar(leer: () -> Pair<String, ByteArray>) {
        tarea?.cancel()
        estado = Estado.Cargando
        tarea = viewModelScope.launch {
            val nuevo = withContext(Dispatchers.Default) {
                try {
                    val (nombre, datos) = leer()
                    val r = Nativo.convertir(datos)
                    if (r.startsWith("0")) Estado.Listo(nombre, r.drop(1), datos.size.toLong())
                    else Estado.Error(r.drop(1))
                } catch (e: Exception) {
                    Estado.Error(e.message ?: "No pude abrir el archivo")
                }
            }
            ensureActive()
            estado = nuevo
        }
    }
}

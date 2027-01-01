package com.autoiajm.app.asistente

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autoiajm.app.data.Ajustes
import com.autoiajm.app.data.local.AutoIajmDatabase
import com.autoiajm.app.data.local.MemoryEntity
import com.autoiajm.app.data.remote.ErrorGemini
import com.autoiajm.app.data.remote.Gemini
import com.autoiajm.app.data.remote.Turno
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** [esAviso]: lo dice la app, no Gemini, así que no forma parte de la conversación. */
data class Mensaje(val texto: String, val esUsuario: Boolean, val esAviso: Boolean = false)

/** El asistente que comparten Inicio, Voz y Auto: una sola conversación. */
class AsistenteViewModel(app: Application) : AndroidViewModel(app) {
    val ajustes = Ajustes(app)
    private val memorias = AutoIajmDatabase.abrir(app).memoryDao()
    val listaDeMemorias = memorias.getAllMemories()

    val mensajes = mutableStateListOf<Mensaje>()
    var pensando by mutableStateOf(false)
        private set

    /** Lo que hay que hacer en el celular. Lo recoge la pantalla, que es quien puede abrir otras apps. */
    private val pendientes = Channel<Accion>(Channel.BUFFERED)
    val acciones = pendientes.receiveAsFlow()

    /** Alguien dijo la palabra clave: la pantalla de voz debe empezar a escuchar. */
    var escucharAlAbrir by mutableStateOf(false)

    fun enviar(texto: String, alResponder: (String) -> Unit = {}) {
        val pregunta = texto.trim()
        if (pregunta.isEmpty() || pensando) return
        val mensaje = Mensaje(pregunta, esUsuario = true)
        mensajes += mensaje
        pensando = true
        viewModelScope.launch {
            try {
                val turnos = mensajes.filterNot { it.esAviso }.takeLast(MAX_TURNOS).dropWhile { !it.esUsuario }
                    .map { Turno(it.texto, it.esUsuario) }
                val crudo = Gemini.pedir(ajustes.clave, turnos, instrucciones(ahora(), loRecordado()), enJson = true)
                val respuesta = leerRespuesta(crudo)
                mensajes += Mensaje(respuesta.texto, esUsuario = false)
                alResponder(respuesta.texto)
                when (val accion = respuesta.accion) {
                    null -> Unit
                    is Accion.Recordar -> recordar(accion.titulo, accion.texto)
                    else -> pendientes.send(accion)
                }
            } catch (e: ErrorGemini) {
                // No quedó contestada: la próxima vez no se manda como parte de la conversación.
                val lugar = mensajes.lastIndexOf(mensaje)
                if (lugar >= 0) mensajes[lugar] = mensaje.copy(esAviso = true)
                avisar(e.message.orEmpty())
                alResponder(e.message.orEmpty())
            } finally {
                pensando = false
            }
        }
    }

    fun avisar(texto: String) {
        mensajes += Mensaje(texto, esUsuario = false, esAviso = true)
    }

    fun borrarConversacion() = mensajes.clear()

    /** Devuelve la respuesta sobre la imagen o lanza [ErrorGemini]. */
    suspend fun mirar(imagenJpeg: ByteArray, pregunta: String): String = Gemini.pedir(
        ajustes.clave,
        listOf(Turno(pregunta, esUsuario = true)),
        "Eres AUTOIAJM. Responde en español sencillo sobre la imagen. Si algo no se ve bien, dilo. " +
            "No uses símbolos de Markdown.",
        imagenJpeg
    )

    suspend fun probarClave(clave: String) {
        Gemini.pedir(clave, listOf(Turno("Responde solo: ok", esUsuario = true)), "Responde en una palabra.")
    }

    fun recordar(titulo: String, texto: String) {
        viewModelScope.launch {
            memorias.insertMemory(MemoryEntity(title = titulo.trim(), content = texto.trim()))
        }
    }

    fun olvidar(memoria: MemoryEntity) {
        viewModelScope.launch { memorias.deleteMemory(memoria) }
    }

    private suspend fun loRecordado() = memorias.ultimas(MAX_MEMORIAS).map {
        listOf(it.title, it.content).filter(String::isNotBlank).joinToString(": ")
    }

    private fun ahora() = LocalDateTime.now()
        .format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy, HH:mm", Locale("es")))

    private companion object {
        const val MAX_TURNOS = 16
        const val MAX_MEMORIAS = 60
    }
}

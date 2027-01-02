package com.autoiajm.app.data

import com.autoiajm.app.data.local.ChatDao
import com.autoiajm.app.data.local.ChatMessageEntity
import com.autoiajm.app.data.local.MemoryDao
import com.autoiajm.app.data.remote.Content
import com.autoiajm.app.data.remote.GeminiClient
import com.autoiajm.app.data.remote.Part
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class ChatRepository(
    private val chatDao: ChatDao,
    private val memoryDao: MemoryDao,
    private val gemini: GeminiClient
) {
    val messages = chatDao.getAll()

    suspend fun addUserMessage(text: String) =
        chatDao.insert(ChatMessageEntity(text = text, isUser = true))

    suspend fun clear() = chatDao.clear()

    /** Contesta a la conversación guardada y guarda la respuesta. [spoken]: se va a leer en voz alta. */
    suspend fun reply(spoken: Boolean = false): String {
        val contents = chatDao.getRecent(HISTORY_LIMIT)
            .asReversed()
            .dropWhile { !it.isUser } // La conversación debe empezar por el usuario.
            .map { Content(listOf(Part(text = it.text)), if (it.isUser) "user" else "model") }
        val answer = gemini.generate(contents, systemPrompt(spoken))
        chatDao.insert(ChatMessageEntity(text = answer, isUser = false))
        return answer
    }

    private suspend fun systemPrompt(spoken: Boolean): String {
        val now = DateFormat.getDateTimeInstance(DateFormat.FULL, DateFormat.SHORT, Locale("es"))
            .format(Date())
        val memories = memoryDao.getRecent(MEMORY_LIMIT)
        return buildString {
            append("Eres AUTOIAJM, un asistente personal en un teléfono Android. ")
            append("Responde en el idioma del usuario, de forma clara y breve, en texto sin formato Markdown. ")
            append("En este chat solo puedes conversar: no puedes crear recordatorios ni alarmas, ")
            append("ni consultar datos en tiempo real, así que nunca afirmes haberlo hecho. ")
            append("Para manejar otras aplicaciones, el usuario debe usar la sección «Auto»; ")
            append("para analizar lo que hay en pantalla, la sección «Visión». ")
            append("Fecha y hora actuales: $now.")
            if (spoken) {
                append(" Ahora estáis conversando en voz alta: contesta como en una charla, con una a tres ")
                append("frases cortas y naturales, sin listas ni emojis, e interésate por lo que te cuenta. ")
                append("Lo que dice el usuario lo escribe un reconocedor de voz y puede tener errores.")
            }
            if (memories.isNotEmpty()) {
                append("\n\nDatos que el usuario ha guardado en su memoria:\n")
                memories.forEach { append("- ${it.title}: ${it.content}\n") }
            }
        }
    }

    private companion object {
        const val HISTORY_LIMIT = 20
        const val MEMORY_LIMIT = 50
    }
}

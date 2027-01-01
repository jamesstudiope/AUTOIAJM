package com.autoiajm.app.speech

import com.autoiajm.app.data.ChatRepository
import com.autoiajm.app.data.remote.GeminiException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Charla por voz: escucha, piensa, contesta hablando y vuelve a escuchar hasta que el usuario se
 * despide o deja de hablar. Funciona también sin ninguna pantalla abierta, mientras la palabra
 * clave mantenga el micrófono. Todos los métodos deben llamarse desde el hilo principal.
 */
class Conversation(
    private val scope: CoroutineScope,
    private val speech: SpeechController,
    private val chat: ChatRepository
) {
    enum class Step { OFF, LISTENING, THINKING, SPEAKING }

    data class State(val step: Step = Step.OFF, val error: String? = null) {
        val active get() = step != Step.OFF
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private var job: Job? = null
    private var silences = 0
    private var lastReply = ""

    /** [first] es lo que se dijo junto a la palabra clave, si se dijo algo. */
    fun start(first: String = "") {
        if (_state.value.active) return
        silences = 0
        lastReply = ""
        if (first.isBlank()) say("Hola, te escucho.", ::listen) else heard(first)
    }

    fun stop() {
        if (_state.value.active) end()
    }

    /** Calla al robot y le da la palabra al usuario. */
    fun interrupt() {
        if (_state.value.step == Step.SPEAKING) listen()
    }

    private fun listen() {
        _state.value = State(Step.LISTENING)
        speech.listen(onFail = ::notHeard) {
            silences = 0
            heard(it)
        }
    }

    private fun heard(text: String) {
        android.util.Log.i("AUTOIAJM", "charla oye $text") // TEMPORAL
        val order = wakeCommand(text) ?: text
        when {
            order.isBlank() -> say("Dime.", ::listen)
            isFarewell(order) -> say("Hasta luego.") { end() }
            isRepeat(order) && lastReply.isNotEmpty() -> say(lastReply, ::listen)
            else -> answer(order)
        }
    }

    private fun answer(text: String) {
        _state.value = State(Step.THINKING)
        job = scope.launch {
            try {
                chat.addUserMessage(text)
                lastReply = chat.reply(spoken = true)
                say(lastReply, ::listen)
            } catch (e: GeminiException) {
                val message = e.message.orEmpty()
                say(message) { end(message) }
            }
        }
    }

    private fun notHeard(message: String, canRetry: Boolean) {
        silences++
        android.util.Log.i("AUTOIAJM", "charla no oye $message") // TEMPORAL
        when {
            !canRetry -> say(message) { end(message) }
            silences == 1 -> listen()
            silences == 2 -> say("¿Sigues ahí?", ::listen)
            else -> say("Hasta luego.") { end() }
        }
    }

    private fun say(text: String, then: () -> Unit) {
        android.util.Log.i("AUTOIAJM", "charla dice $text") // TEMPORAL
        _state.value = State(Step.SPEAKING)
        speech.speak(forSpeech(text)) { error -> if (error == null) then() else end(error) }
    }

    private fun end(error: String? = null) {
        android.util.Log.i("AUTOIAJM", "charla fin $error") // TEMPORAL
        job?.cancel()
        job = null
        _state.value = State(error = error)
        speech.stop() // Devuelve el micrófono a la palabra clave.
    }
}

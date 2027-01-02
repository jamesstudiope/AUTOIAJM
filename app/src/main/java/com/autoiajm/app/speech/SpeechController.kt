package com.autoiajm.app.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.autoiajm.app.services.VoiceWakeController
import com.autoiajm.app.services.VoiceWakeService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Dictado y lectura en voz alta. Mientras usa el audio, pausa la escucha de la palabra clave.
 * Todos los métodos deben llamarse desde el hilo principal.
 */
class SpeechController(context: Context) {
    enum class Phase { IDLE, LISTENING, SPEAKING }

    data class State(
        val phase: Phase = Phase.IDLE,
        val partial: String = "",
        val error: String? = null
    )

    private val context = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    /** Se reutiliza entre frases: si se destruye y se crea otro enseguida, Android suele perder la conexión. */
    private var recognizer: SpeechRecognizer? = null

    /** Cambia con cada escucha, para ignorar los avisos de las anteriores. */
    private var turn = 0
    private var pendingStart: Runnable? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null
    private var utterance = 0
    private var onSpoken: ((String?) -> Unit)? = null

    val isRecognitionAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    /**
     * Escucha una frase. [onFail] recibe el error y si vale la pena volver a escuchar.
     * Si otra llamada interrumpe la escucha, no se avisa.
     */
    fun listen(onFail: (String, Boolean) -> Unit = { _, _ -> }, onResult: (String) -> Unit) {
        stop()
        val problem = when {
            !VoiceWakeController.hasMicPermission(context) -> "Falta el permiso de micrófono."
            !isRecognitionAvailable ->
                "Este teléfono no tiene un servicio de reconocimiento de voz. Instala o activa la app de Google."
            else -> null
        }
        if (problem != null) {
            finish(problem)
            onFail(problem, false)
            return
        }
        VoiceWakeService.pause()
        _state.value = State(Phase.LISTENING)
        // Da tiempo a que la palabra clave suelte el micrófono.
        startIn(300, retries = 3, onFail, onResult)
    }

    private fun startIn(delayMs: Long, retries: Int, onFail: (String, Boolean) -> Unit, onResult: (String) -> Unit) {
        val start = Runnable { startRecognizer(retries, onFail, onResult) }
        pendingStart = start
        handler.postDelayed(start, delayMs)
    }

    private fun startRecognizer(retries: Int, onFail: (String, Boolean) -> Unit, onResult: (String) -> Unit) {
        val mine = ++turn
        val current = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        current.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(partialResults: Bundle?) {
                if (turn != mine) return
                val partial = partialResults.bestMatch()
                // Algunos reconocedores mandan un parcial vacío al terminar.
                if (partial.isNotBlank()) _state.value = State(Phase.LISTENING, partial)
            }

            override fun onResults(results: Bundle?) {
                if (turn != mine) return
                end(results.bestMatch(), "No te he entendido. Inténtalo otra vez.", true)
            }

            override fun onError(error: Int) {
                if (turn != mine) return
                if (error in CONNECTION_ERRORS) {
                    recognizer = null
                    current.destroy()
                    if (retries > 0) {
                        turn++
                        startIn(1_000, retries - 1, onFail, onResult)
                        return
                    }
                }
                end("", describeError(error), error in SILENCE_ERRORS)
            }

            private fun end(result: String, error: String, canRetry: Boolean) {
                // A veces se pierde el resultado final, pero ya se había entendido la frase.
                val text = result.ifBlank { if (canRetry) _state.value.partial else "" }.trim()
                if (text.isEmpty()) {
                    finish(error)
                    onFail(error, canRetry)
                } else {
                    finish()
                    onResult(text)
                }
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        current.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        )
    }

    /** [onDone] recibe null al terminar de hablar, o el error. Si otra llamada lo interrumpe, no se avisa. */
    fun speak(text: String, onDone: (String?) -> Unit = {}) {
        stop()
        onSpoken = onDone
        VoiceWakeService.pause()
        _state.value = State(Phase.SPEAKING)
        pendingSpeech = text
        if (tts == null) {
            tts = TextToSpeech(context) { status ->
                handler.post {
                    if (status == TextToSpeech.SUCCESS) {
                        ttsReady = true
                        configureTts()
                        speakPending()
                    } else {
                        tts = null
                        spoken("No se pudo iniciar la voz. Instala o activa «Servicios de voz de Google».")
                    }
                }
            }
        } else if (ttsReady) {
            speakPending()
        }
    }

    private fun configureTts() {
        val engine = tts ?: return
        val locale = VOICES.map(Locale::forLanguageTag)
            .firstOrNull { engine.isLanguageAvailable(it) >= TextToSpeech.LANG_COUNTRY_AVAILABLE }
        engine.setLanguage(locale ?: Locale("es"))
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = ended(utteranceId, null)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = ended(utteranceId, "Falló la lectura en voz alta.")

            private fun ended(id: String?, error: String?) {
                handler.post {
                    if (id == utterance.toString() && _state.value.phase == Phase.SPEAKING) spoken(error)
                }
            }
        })
    }

    private fun speakPending() {
        val text = pendingSpeech ?: return
        pendingSpeech = null
        val limited = text.take(TextToSpeech.getMaxSpeechInputLength() - 1)
        utterance++
        if (tts?.speak(limited, TextToSpeech.QUEUE_FLUSH, null, utterance.toString()) != TextToSpeech.SUCCESS) {
            spoken("Falló la lectura en voz alta.")
        }
    }

    private fun spoken(error: String?) {
        val done = onSpoken
        onSpoken = null
        finish(error)
        done?.invoke(error)
    }

    fun stop() {
        pendingStart?.let(handler::removeCallbacks)
        pendingStart = null
        pendingSpeech = null
        onSpoken = null
        tts?.takeIf { ttsReady }?.stop()
        finish()
    }

    private fun finish(error: String? = null) {
        turn++
        recognizer?.cancel()
        _state.value = State(error = error)
        VoiceWakeService.resume()
    }

    private fun Bundle?.bestMatch(): String =
        this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    companion object {
        fun describeError(error: Int): String = when (error) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "No te he oído. Inténtalo otra vez."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "El reconocimiento de voz necesita conexión a internet."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso de micrófono."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El micrófono está ocupado. Inténtalo en un momento."
            else -> "Falló el reconocimiento de voz (código $error)."
        }

        private const val LANGUAGE = "es-PE"

        /** Por orden de preferencia; casi ningún motor tiene una voz peruana. */
        private val VOICES = listOf(LANGUAGE, "es-US", "es-MX", "es-ES")

        val SILENCE_ERRORS = setOf(SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT)

        /** El reconocedor no llegó a escuchar; suele funcionar al volver a intentarlo. */
        private val CONNECTION_ERRORS = setOf(
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            SpeechRecognizer.ERROR_CLIENT,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED
        )
    }
}

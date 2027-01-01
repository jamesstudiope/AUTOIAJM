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

    private var recognizer: SpeechRecognizer? = null
    private var pendingStart: Runnable? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null
    private var utterance = 0

    val isRecognitionAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun listen(onResult: (String) -> Unit) {
        stop()
        if (!VoiceWakeController.hasMicPermission(context)) {
            finish("Falta el permiso de micrófono.")
            return
        }
        if (!isRecognitionAvailable) {
            finish("Este teléfono no tiene un servicio de reconocimiento de voz. Instala o activa la app de Google.")
            return
        }
        VoiceWakeService.pause()
        _state.value = State(Phase.LISTENING)
        // Da tiempo a que la palabra clave suelte el micrófono.
        val start = Runnable { startRecognizer(onResult) }
        pendingStart = start
        handler.postDelayed(start, 300)
    }

    private fun startRecognizer(onResult: (String) -> Unit) {
        val current = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = current
        current.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== current) return
                _state.value = State(Phase.LISTENING, partial = partialResults.bestMatch())
            }

            override fun onResults(results: Bundle?) {
                if (recognizer !== current) return
                val text = results.bestMatch().trim()
                if (text.isEmpty()) {
                    finish("No te he entendido. Inténtalo otra vez.")
                } else {
                    finish()
                    onResult(text)
                }
            }

            override fun onError(error: Int) {
                if (recognizer !== current) return
                finish(describeError(error))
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

    fun speak(text: String) {
        stop()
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
                        finish("No se pudo iniciar la lectura en voz alta.")
                    }
                }
            }
        } else if (ttsReady) {
            speakPending()
        }
    }

    private fun configureTts() {
        val engine = tts ?: return
        if (engine.setLanguage(Locale.forLanguageTag(LANGUAGE)) < TextToSpeech.LANG_AVAILABLE) {
            engine.setLanguage(Locale("es"))
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = ended(utteranceId, null)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = ended(utteranceId, "Falló la lectura en voz alta.")

            private fun ended(id: String?, error: String?) {
                handler.post {
                    if (id == utterance.toString() && _state.value.phase == Phase.SPEAKING) finish(error)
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
            finish("Falló la lectura en voz alta.")
        }
    }

    fun stop() {
        pendingStart?.let(handler::removeCallbacks)
        pendingStart = null
        pendingSpeech = null
        tts?.takeIf { ttsReady }?.stop()
        finish()
    }

    private fun finish(error: String? = null) {
        val old = recognizer
        recognizer = null
        old?.destroy()
        _state.value = State(error = error)
        VoiceWakeService.resume()
    }

    private fun Bundle?.bestMatch(): String =
        this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    private fun describeError(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "No te he oído. Inténtalo otra vez."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "El reconocimiento de voz necesita conexión a internet."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso de micrófono."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El micrófono está ocupado. Inténtalo en un momento."
        else -> "Falló el reconocimiento de voz (código $error)."
    }

    private companion object {
        const val LANGUAGE = "es-PE"
    }
}

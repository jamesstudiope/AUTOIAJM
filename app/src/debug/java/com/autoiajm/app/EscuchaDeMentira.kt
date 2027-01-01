package com.autoiajm.app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import java.net.URL
import kotlin.concurrent.thread

/**
 * Solo para las pruebas: reconocedor de voz que «oye» las frases que le da pruebas/gemini_de_mentira.py.
 * No forma parte del APK que se publica.
 */
class EscuchaDeMentira : RecognitionService() {
    private val handler = Handler(Looper.getMainLooper())
    private var turno = 0

    override fun onStartListening(intent: Intent, listener: Callback) {
        val mio = ++turno
        android.util.Log.i("AUTOIAJM", "oreja $mio empieza") // TEMPORAL
        listener.readyForSpeech(Bundle())
        thread {
            val limite = System.currentTimeMillis() + 4_000
            var frase = ""
            while (frase.isEmpty() && mio == turno && System.currentTimeMillis() < limite) {
                Thread.sleep(300)
                if (mio == turno) {
                    frase = runCatching { URL(BuildConfig.GEMINI_URL + "frase").readText() }.getOrDefault("")
                }
            }
            android.util.Log.i("AUTOIAJM", "oreja $mio de $turno: $frase") // TEMPORAL
            handler.post { if (mio == turno) contestar(listener, frase) }
        }
    }

    private fun contestar(listener: Callback, frase: String) = runCatching {
        if (frase.isEmpty()) {
            listener.error(SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
            return@runCatching
        }
        val palabras = Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(frase))
        }
        listener.beginningOfSpeech()
        listener.partialResults(palabras)
        listener.endOfSpeech()
        listener.results(palabras)
    }

    override fun onCancel(listener: Callback) {
        android.util.Log.i("AUTOIAJM", "oreja cancela $turno") // TEMPORAL
        turno++
    }

    override fun onStopListening(listener: Callback) {
        turno++
    }
}

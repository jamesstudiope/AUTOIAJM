package com.autoiajm.app.asistente

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Lee las respuestas en voz alta con la voz del celular. */
class Voz(context: Context, private val alTerminar: () -> Unit) {
    private val principal = Handler(Looper.getMainLooper())
    private var lista = false
    private var pendiente: String? = null // Lo que se pidió decir antes de que la voz cargara.
    private val lector: TextToSpeech = TextToSpeech(context.applicationContext) { principal.post { preparar(it) } }

    private fun preparar(estado: Int) {
        if (estado != TextToSpeech.SUCCESS) {
            if (pendiente != null) alTerminar()
            pendiente = null
            return
        }
        if (lector.setLanguage(Locale("es", "PE")) < TextToSpeech.LANG_AVAILABLE) lector.setLanguage(Locale("es"))
        lector.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = avisar()
            override fun onStop(id: String?, interrumpida: Boolean) = Unit

            @Deprecated("Android exige tenerlo")
            override fun onError(id: String?) = avisar()
            private fun avisar() {
                principal.post(alTerminar)
            }
        })
        lista = true
        pendiente?.let(::decir)
        pendiente = null
    }

    fun decir(texto: String) {
        if (!lista) {
            pendiente = texto
            return
        }
        val corto = texto.take(TextToSpeech.getMaxSpeechInputLength() - 1)
        if (lector.speak(corto, TextToSpeech.QUEUE_FLUSH, null, "respuesta") != TextToSpeech.SUCCESS) alTerminar()
    }

    fun callar() {
        pendiente = null
        lector.stop()
    }

    fun cerrar() {
        callar()
        lector.shutdown()
    }
}

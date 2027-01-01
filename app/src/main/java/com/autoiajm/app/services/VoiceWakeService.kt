package com.autoiajm.app.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import com.autoiajm.app.MainActivity
import java.text.Normalizer

class VoiceWakeService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isPausedByChat = false
    private var isDestroyed = false
    private var lastTriggerTimeMs = 0L

    private val wakeKeywords = listOf(
        "autoiajm",
        "auto iajm",
        "oye james",
        "hola auto"
    )

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        activo = true
        startForegroundWithMicType(buildNotification())
        mainHandler.post { initAndStartRecognizer() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE_MIC -> {
                isPausedByChat = true
                mainHandler.removeCallbacksAndMessages(null)
                releaseRecognizer()
                return START_STICKY
            }
            ACTION_RESUME_MIC -> {
                isPausedByChat = false
                if (!isDestroyed) {
                    mainHandler.post { initAndStartRecognizer() }
                }
                return START_STICKY
            }
        }

        if (!isPausedByChat && !isListening && !isDestroyed) {
            mainHandler.post { initAndStartRecognizer() }
        }
        return START_STICKY
    }

    private fun startForegroundWithMicType(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun initAndStartRecognizer() {
        if (isDestroyed || isPausedByChat) return

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return
        }

        releaseRecognizer()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val transcript = matches.firstOrNull().orEmpty()

                if (containsWakeWord(transcript)) {
                    triggerWakeWordOnce(transcript)
                } else {
                    scheduleRestart(delayMs = 450L)
                }
            }

            override fun onError(error: Int) {
                isListening = false
                if (isPausedByChat || isDestroyed) return

                val delay = when (error) {
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1500L
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 500L
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        stopSelf()
                        return
                    }
                    else -> 1200L
                }
                scheduleRestart(delayMs = delay)
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (containsWakeWord(partial)) {
                    triggerWakeWordOnce(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        speechRecognizer = recognizer
        startListeningCycle()
    }

    private fun triggerWakeWordOnce(transcript: String) {
        val now = System.currentTimeMillis()
        if (now - lastTriggerTimeMs < COOLDOWN_MS) return
        lastTriggerTimeMs = now

        // Pausa el micrófono del servicio para no chocar con el chat al abrir MainActivity
        isPausedByChat = true
        mainHandler.removeCallbacksAndMessages(null)
        releaseRecognizer()

        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("wake_word_triggered", true)
            putExtra("transcript", transcript)
        }
        startActivity(openIntent)
    }

    private fun startListeningCycle() {
        if (isDestroyed || isPausedByChat || isListening) return
        val recognizer = speechRecognizer ?: return

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-PE")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListening = false
            scheduleRestart(delayMs = 1500L)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (isDestroyed || isPausedByChat) return
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (!isDestroyed && !isPausedByChat) {
                initAndStartRecognizer()
            }
        }, delayMs)
    }

    private fun containsWakeWord(text: String): Boolean {
        val clean = normalize(text)
        return wakeKeywords.any { clean.contains(normalize(it)) }
    }

    private fun normalize(input: String): String {
        val noAccents = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
        return noAccents.replace("\\s+".toRegex(), " ").trim()
    }

    private fun releaseRecognizer() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
            isListening = false
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Escucha por voz AUTOIAJM",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("AUTOIAJM escuchando")
            .setContentText("Di una palabra clave para activar el asistente")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        isDestroyed = true
        activo = false
        isPausedByChat = true
        mainHandler.removeCallbacksAndMessages(null)
        releaseRecognizer()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        /** Si el servicio está encendido. Las pantallas lo muestran. */
        var activo by mutableStateOf(false)
            private set

        private const val CHANNEL_ID = "autoiajm_voice_wake_channel"
        private const val NOTIFICATION_ID = 4041
        private const val COOLDOWN_MS = 3500L

        const val ACTION_PAUSE_MIC = "com.autoiajm.app.services.action.PAUSE_MIC"
        const val ACTION_RESUME_MIC = "com.autoiajm.app.services.action.RESUME_MIC"
    }
}

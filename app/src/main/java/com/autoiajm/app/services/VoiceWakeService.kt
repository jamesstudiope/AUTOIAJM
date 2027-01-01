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
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.autoiajm.app.MainActivity
import com.autoiajm.app.R
import com.autoiajm.app.app
import com.autoiajm.app.automation.normalizeText
import com.autoiajm.app.speech.SpeechController
import com.autoiajm.app.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class VoiceWakeService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isPausedByChat = false
    private var isDestroyed = false
    private var lastTriggerTimeMs = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        if (!startForegroundWithMicType(buildNotification())) {
            stopSelf()
            return
        }
        instance = this
        _running.value = true
        mainHandler.post { initAndStartRecognizer() }
    }

    // Android no permite reiniciar un servicio de micrófono desde segundo plano.
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_NOT_STICKY
    }

    /** Libera el micrófono mientras la app escucha o habla. */
    private fun pauseMic() {
        isPausedByChat = true
        mainHandler.removeCallbacksAndMessages(null)
        releaseRecognizer()
    }

    private fun resumeMic() {
        if (isDestroyed || !isPausedByChat) return
        isPausedByChat = false
        scheduleRestart(delayMs = 800L)
    }

    private fun startForegroundWithMicType(notification: Notification): Boolean = try {
        // En Android 10 todavía no existe el tipo «micrófono» y no debe indicarse.
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        true
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalStateException) {
        false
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
                    triggerWakeWordOnce()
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
                    triggerWakeWordOnce()
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        speechRecognizer = recognizer
        startListeningCycle()
    }

    private fun triggerWakeWordOnce() {
        val now = System.currentTimeMillis()
        if (now - lastTriggerTimeMs < COOLDOWN_MS) {
            scheduleRestart(delayMs = COOLDOWN_MS)
            return
        }
        lastTriggerTimeMs = now

        // Libera el micrófono para que la pantalla de voz pueda escuchar la orden.
        pauseMic()

        if (Settings.canDrawOverlays(this)) {
            startActivity(openVoiceIntent())
        } else {
            // Sin permiso de superposición, Android no deja abrir la app desde segundo plano.
            getSystemService(NotificationManager::class.java).notify(
                WAKE_NOTIFICATION_ID,
                NotificationCompat.Builder(this, WAKE_CHANNEL_ID)
                    .setContentTitle("Te escucho")
                    .setContentText("Toca para hablar con AUTOIAJM")
                    .setSmallIcon(R.drawable.ic_notification)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(
                        PendingIntent.getActivity(
                            this, REQUEST_WAKE, openVoiceIntent(),
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                        )
                    )
                    .build()
            )
        }
        // Si la app no llega a usar el micrófono, vuelve a esperar la palabra clave.
        mainHandler.postDelayed({
            if (application.app.speech.state.value.phase == SpeechController.Phase.IDLE) resumeMic()
        }, RESUME_FALLBACK_MS)
    }

    private fun openVoiceIntent() = Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .putExtra(MainActivity.EXTRA_ROUTE, Routes.VOICE)
        .putExtra(MainActivity.EXTRA_WAKE_WORD, true)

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
        val clean = normalizeText(text)
        return WAKE_KEYWORDS.any { clean.contains(it) }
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
        getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_ID, "Escucha por voz", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(WAKE_CHANNEL_ID, "Palabra clave detectada", NotificationManager.IMPORTANCE_HIGH)
            )
        )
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
            .setContentText("Di «Oye James» u «Hola auto»")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .addAction(
                0,
                "Detener",
                PendingIntent.getService(
                    this,
                    REQUEST_STOP,
                    Intent(this, VoiceWakeService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()
    }

    override fun onDestroy() {
        isDestroyed = true
        pauseMic()
        if (instance === this) instance = null
        _running.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "autoiajm_voice_wake_channel"
        private const val NOTIFICATION_ID = 4041
        private const val COOLDOWN_MS = 3500L

        private const val WAKE_CHANNEL_ID = "autoiajm_wake_detected"
        private const val WAKE_NOTIFICATION_ID = 4043
        private const val RESUME_FALLBACK_MS = 10_000L
        private const val REQUEST_WAKE = 1
        private const val REQUEST_STOP = 3
        private const val ACTION_STOP = "com.autoiajm.app.services.action.STOP"

        /** En minúsculas y sin acentos, como las devuelve normalizeText. */
        private val WAKE_KEYWORDS = listOf("autoiajm", "auto iajm", "oye james", "hola auto")

        private var instance: VoiceWakeService? = null
        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running

        /** Llamar desde el hilo principal. */
        fun pause() {
            instance?.pauseMic()
        }

        /** Llamar desde el hilo principal. */
        fun resume() {
            instance?.resumeMic()
        }
    }
}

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
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.autoiajm.app.MainActivity
import com.autoiajm.app.R
import com.autoiajm.app.app
import com.autoiajm.app.speech.SpeechController
import com.autoiajm.app.speech.wakeCommand
import com.autoiajm.app.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class VoiceWakeService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isPausedByChat = false
    private var isDestroyed = false
    private var failures = 0
    private var wakeLock: PowerManager.WakeLock? = null

    /** Lo oído desde la palabra clave; null si todavía no se ha dicho. */
    private var heard: String? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        if (!startForegroundWithMicType(buildNotification())) {
            stopSelf()
            return
        }
        instance = this
        _running.value = true
        _problem.value = null
        // Sin esto, con la pantalla apagada el procesador se duerme y la escucha no se reinicia.
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autoiajm:palabra-clave")
            .apply { acquire() }
        mainHandler.post { initAndStartRecognizer() }
    }

    // Android no permite reiniciar un servicio de micrófono desde segundo plano.
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            app.preferences.wakeEnabled = false
            app.conversation.stop()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    /** Libera el micrófono mientras la app escucha o habla. */
    private fun pauseMic() {
        isPausedByChat = true
        mainHandler.removeCallbacksAndMessages(null)
        speechRecognizer?.cancel()
        isListening = false
        heard = null
    }

    private fun resumeMic() {
        if (isDestroyed || !isPausedByChat || app.conversation.state.value.active) return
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
        if (app.conversation.state.value.active) { // Se encendió en mitad de una charla.
            isPausedByChat = true
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return
        }

        // Se reutiliza entre frases: si se destruye y se crea otro enseguida, Android suele perder la conexión.
        if (speechRecognizer == null) createRecognizer()
        startListeningCycle()
    }

    private fun createRecognizer() {
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
            }

            override fun onResults(results: Bundle?) {
                if (isPausedByChat || isDestroyed) return
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                works()
                matches.firstOrNull()?.takeIf { it.isNotBlank() }?.let { _lastHeard.value = it }
                heard = matches.firstNotNullOfOrNull(::wakeCommand) ?: heard
                if (heard != null) startConversation() else scheduleRestart(delayMs = 450L)
            }

            override fun onError(error: Int) {
                isListening = false
                if (isPausedByChat || isDestroyed) return
                if (heard != null) {
                    startConversation()
                    return
                }

                if (error in SpeechController.SILENCE_ERRORS) works() else fails(error)
                val delay = when (error) {
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1500L
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 500L
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        stopSelf()
                        return
                    }
                    else -> {
                        destroyRecognizer()
                        1500L
                    }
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
                if (isPausedByChat || isDestroyed) return
                val command = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstNotNullOfOrNull(::wakeCommand) ?: return
                // Deja terminar la frase («Oye James, ¿qué tal?»), pero sin esperar para siempre.
                if (heard == null) mainHandler.postDelayed(::startConversation, MAX_PHRASE_MS)
                heard = command
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        speechRecognizer = recognizer
    }

    private fun works() {
        failures = 0
        show(null)
    }

    /** Un fallo suelto es normal; si se repite, se explica en el aviso y en la pantalla de voz. */
    private fun fails(error: Int) {
        failures++
        if (failures >= FAILURES_TO_WARN) show(SpeechController.describeError(error))
    }

    private fun show(problem: String?) {
        if (_problem.value == problem) return
        _problem.value = problem
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    private fun startConversation() {
        val command = heard ?: return
        pauseMic()
        app.conversation.start(command)
        // Si Android no deja abrir la pantalla desde segundo plano, la charla sigue solo con la voz.
        startActivity(openVoiceIntent())
    }

    private fun openVoiceIntent() = Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .putExtra(MainActivity.EXTRA_ROUTE, Routes.VOICE)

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

    private fun destroyRecognizer() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        isListening = false
    }

    private fun createNotificationChannel() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Escucha por voz", NotificationManager.IMPORTANCE_LOW)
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
            .setContentTitle(if (_problem.value == null) "AUTOIAJM escuchando" else "AUTOIAJM no puede escuchar")
            .setContentText(_problem.value ?: "Di «Oye James» u «Hola auto»")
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
        destroyRecognizer()
        wakeLock?.release()
        if (instance === this) instance = null
        _running.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "autoiajm_voice_wake_channel"
        private const val NOTIFICATION_ID = 4041
        private const val FAILURES_TO_WARN = 4
        private const val MAX_PHRASE_MS = 6_000L
        private const val REQUEST_STOP = 3
        private const val ACTION_STOP = "com.autoiajm.app.services.action.STOP"

        private var instance: VoiceWakeService? = null
        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running

        private val _problem = MutableStateFlow<String?>(null)
        val problem: StateFlow<String?> = _problem

        /** Solo en memoria: ayuda a saber si entiende la palabra clave. */
        private val _lastHeard = MutableStateFlow("")
        val lastHeard: StateFlow<String> = _lastHeard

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

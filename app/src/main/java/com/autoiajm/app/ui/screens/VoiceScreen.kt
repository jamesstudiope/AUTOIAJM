package com.autoiajm.app.ui.screens

import android.Manifest
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.autoiajm.app.app
import com.autoiajm.app.services.VoiceWakeController
import com.autoiajm.app.services.VoiceWakeService
import com.autoiajm.app.speech.SpeechController.Phase
import com.autoiajm.app.ui.ChatViewModel
import com.autoiajm.app.ui.components.ErrorText
import com.autoiajm.app.ui.components.ModuleScaffold
import com.autoiajm.app.ui.components.Panel
import com.autoiajm.app.ui.components.rememberPermissionRequest
import com.autoiajm.app.ui.theme.*

@Composable
fun VoiceScreen(chat: ChatViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val speech = app.speech
    val speechState by speech.state.collectAsState()
    val sending by chat.sending.collectAsState()
    val chatError by chat.error.collectAsState()
    val messages by chat.messages.collectAsState()
    val wakeRequested by app.wakeRequested.collectAsState()
    val wakeRunning by VoiceWakeService.running.collectAsState()
    var notice by remember { mutableStateOf<String?>(null) }
    // Evita que una respuesta tardía empiece a hablar cuando ya se ha salido de la pantalla.
    val visible = remember { mutableStateOf(true) }

    val talk = rememberPermissionRequest(Manifest.permission.RECORD_AUDIO) { granted ->
        notice = null
        if (granted) {
            speech.listen { heard -> chat.send(heard) { reply -> if (visible.value) speech.speak(reply) } }
        } else {
            notice = "Falta el permiso de micrófono."
        }
    }
    val enableWake = rememberPermissionRequest(
        Manifest.permission.RECORD_AUDIO,
        includeNotifications = true
    ) { granted ->
        notice = when {
            !granted -> "Falta el permiso de micrófono."
            !speech.isRecognitionAvailable -> "Este teléfono no tiene un servicio de reconocimiento de voz."
            !VoiceWakeController.start(context) -> "Android no permitió iniciar la escucha."
            else -> null
        }
    }

    LaunchedEffect(wakeRequested) {
        if (wakeRequested) {
            app.wakeRequested.value = false
            if (!sending) talk()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            visible.value = false
            speech.stop()
        }
    }

    ModuleScaffold("Voz", onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            val busy = speechState.phase != Phase.IDLE
            FilledIconButton(
                enabled = !sending,
                onClick = { if (busy) speech.stop() else talk() },
                shape = CircleShape,
                modifier = Modifier.size(112.dp)
            ) {
                Icon(
                    if (busy) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (busy) "Detener" else "Hablar",
                    modifier = Modifier.size(48.dp)
                )
            }
            Text(
                when {
                    sending -> "Pensando…"
                    speechState.phase == Phase.LISTENING -> speechState.partial.ifBlank { "Te escucho…" }
                    speechState.phase == Phase.SPEAKING -> "Respondiendo…"
                    else -> "Toca para hablar"
                },
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            (notice ?: speechState.error ?: chatError.takeIf { !sending })?.let { ErrorText(it) }

            messages.takeLast(2).forEach { message ->
                Panel {
                    Text(if (message.isUser) "Tú" else "AUTOIAJM", color = NeonCyan)
                    Text(message.text, color = TextPrimary)
                }
            }

            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Palabra clave", color = TextPrimary)
                        Text(
                            "Di «Oye James» u «Hola auto» para hablar sin tocar el teléfono.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = wakeRunning,
                        onCheckedChange = { if (it) enableWake() else VoiceWakeController.stop(context) }
                    )
                }
                Text(
                    "Mantiene el micrófono activo y gasta más batería. En algunos teléfonos suena un " +
                        "aviso cada vez que se reinicia la escucha.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                if (wakeRunning && !Settings.canDrawOverlays(context)) {
                    Text(
                        "Sin el permiso de superposición (en Ajustes), al oír la palabra clave verás una " +
                            "notificación en lugar de abrirse la app.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

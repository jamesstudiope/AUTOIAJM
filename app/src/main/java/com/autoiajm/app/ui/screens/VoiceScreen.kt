package com.autoiajm.app.ui.screens

import android.Manifest
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.autoiajm.app.app
import com.autoiajm.app.services.VoiceWakeController
import com.autoiajm.app.services.VoiceWakeService
import com.autoiajm.app.speech.Conversation.Step
import com.autoiajm.app.ui.ChatViewModel
import com.autoiajm.app.ui.components.ErrorText
import com.autoiajm.app.ui.components.ModuleScaffold
import com.autoiajm.app.ui.components.Panel
import com.autoiajm.app.ui.components.RobotFace
import com.autoiajm.app.ui.components.rememberPermissionRequest
import com.autoiajm.app.ui.theme.*

@Composable
fun VoiceScreen(chat: ChatViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val conversation = app.conversation
    val state by conversation.state.collectAsState()
    val speechState by app.speech.state.collectAsState()
    val messages by chat.messages.collectAsState()
    val talkRequested by app.talkRequested.collectAsState()
    val wakeRunning by VoiceWakeService.running.collectAsState()
    var notice by remember { mutableStateOf<String?>(null) }

    val talk = rememberPermissionRequest(Manifest.permission.RECORD_AUDIO) { granted ->
        notice = if (granted) null else "Falta el permiso de micrófono."
        if (granted) conversation.start()
    }
    val enableWake = rememberPermissionRequest(
        Manifest.permission.RECORD_AUDIO,
        includeNotifications = true
    ) { granted ->
        notice = when {
            !granted -> "Falta el permiso de micrófono."
            !app.speech.isRecognitionAvailable -> "Este teléfono no tiene un servicio de reconocimiento de voz."
            !VoiceWakeController.start(context) -> "Android no permitió iniciar la escucha."
            else -> null
        }
        app.preferences.wakeEnabled = notice == null
    }
    val toggle = { if (state.active) conversation.stop() else talk() }

    LaunchedEffect(talkRequested) {
        if (talkRequested) {
            app.talkRequested.value = false
            talk()
        }
    }
    DisposableEffect(Unit) {
        onDispose { conversation.stop() }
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
            RobotFace(
                size = 140.dp,
                glow = when (state.step) {
                    Step.LISTENING -> SuccessGreen
                    Step.THINKING -> CyberViolet
                    else -> NeonCyan
                },
                active = state.active,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clip(CircleShape)
                    .clickable(onClick = toggle)
            )
            Text(
                when (state.step) {
                    Step.LISTENING -> speechState.partial.ifBlank { "Te escucho…" }
                    Step.THINKING -> "Pensando…"
                    Step.SPEAKING -> "Hablando…"
                    Step.OFF -> "Toca y conversamos"
                },
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = toggle) { Text(if (state.active) "Terminar" else "Conversar") }
                if (state.step == Step.SPEAKING) {
                    OutlinedButton(onClick = conversation::interrupt) { Text("Interrumpir") }
                }
            }
            (notice ?: state.error)?.let { ErrorText(it) }

            messages.takeLast(2).forEach { message ->
                Panel {
                    Text(if (message.isUser) "Tú" else "AUTOIAJM", color = NeonCyan)
                    Text(message.text, color = TextPrimary)
                }
            }

            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Palabra clave", color = TextPrimary, modifier = Modifier.weight(1f))
                    Switch(
                        checked = wakeRunning,
                        onCheckedChange = {
                            if (it) {
                                enableWake()
                            } else {
                                app.preferences.wakeEnabled = false
                                VoiceWakeController.stop(context)
                            }
                        },
                        modifier = Modifier.semantics { contentDescription = "Activar palabra clave" }
                    )
                }
                Hint("«Oye James» u «Hola auto»: empiezo a conversar sin que toques el teléfono.")
                Hint("«Repite»: lo digo otra vez.")
                Hint("«Adiós» o «Eso es todo»: termino la charla.")
                Hint(
                    "La palabra clave mantiene el micrófono activo y gasta más batería. En algunos " +
                        "teléfonos suena un aviso cada vez que se reinicia la escucha."
                )
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
}

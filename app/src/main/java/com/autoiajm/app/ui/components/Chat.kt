package com.autoiajm.app.ui.components

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoiajm.app.app
import com.autoiajm.app.data.local.ChatMessageEntity
import com.autoiajm.app.speech.SpeechController
import com.autoiajm.app.ui.ChatViewModel
import com.autoiajm.app.ui.theme.*

/** Historial, errores y barra de escritura. */
@Composable
fun ChatPanel(chat: ChatViewModel, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val messages by chat.messages.collectAsState()
    val sending by chat.sending.collectAsState()
    val error by chat.error.collectAsState()
    val apiKey by context.app.preferences.apiKey.collectAsState()
    val listState = rememberLazyListState()
    val extraItem = sending || error != null

    // También cambia al abrir o cerrar el teclado: sin volver a bajar, lo último quedaría fuera de la vista.
    val height by remember { derivedStateOf { listState.layoutInfo.viewportSize.height } }

    LaunchedEffect(messages.size, sending, error, height) {
        val count = messages.size + if (extraItem) 1 else 0
        if (count > 0) listState.scrollToItem(count - 1)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val shape = RoundedCornerShape(20.dp)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(shape)
                .background(GlassPanelColor)
                .border(1.dp, NeonCyan.copy(alpha = 0.25f), shape)
        ) {
            if (messages.isEmpty() && !extraItem) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (apiKey.isBlank()) {
                        Text("Para empezar, guarda tu clave de Gemini.", color = TextSecondary, fontSize = 13.sp)
                        TextButton(onClick = onOpenSettings) { Text("Abrir Ajustes") }
                    } else {
                        Text("Escribe o dicta tu primer mensaje.", color = TextSecondary, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { ChatBubble(it) }
                    if (sending) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Pensando…", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                    } else {
                        error?.let { message ->
                            item {
                                Column {
                                    ErrorText(message)
                                    if (messages.lastOrNull()?.isUser == true) {
                                        TextButton(onClick = chat::retry) { Text("Reintentar") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        ChatInputBar(sending = sending, onSend = { chat.send(it) })
    }
}

/** [onSend] devuelve true si el mensaje se ha aceptado. */
@Composable
private fun ChatInputBar(sending: Boolean, onSend: (String) -> Boolean) {
    val app = LocalContext.current.app
    val speech = app.speech
    val speechState by speech.state.collectAsState()
    val listening = speechState.phase == SpeechController.Phase.LISTENING
    var text by rememberSaveable { mutableStateOf("") }
    var dictationError by remember { mutableStateOf<String?>(null) }
    var dictating by remember { mutableStateOf(false) }

    LaunchedEffect(speechState) {
        if (dictating && !listening) {
            dictationError = speechState.error
            dictating = false
        }
    }
    DisposableEffect(Unit) {
        onDispose { if (dictating) speech.stop() }
    }

    val startDictation = rememberPermissionRequest(Manifest.permission.RECORD_AUDIO) { granted ->
        if (granted) {
            dictationError = null
            app.conversation.stop()
            speech.listen { text = listOf(text.trim(), it).filter(String::isNotEmpty).joinToString(" ") }
            dictating = speech.state.value.phase == SpeechController.Phase.LISTENING
            if (!dictating) dictationError = speech.state.value.error
        } else {
            dictationError = "Falta el permiso de micrófono."
        }
    }

    Column {
        dictationError?.let { ErrorText(it, Modifier.padding(start = 12.dp, bottom = 6.dp)) }
        val shape = RoundedCornerShape(30.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(DarkNavySurface)
                .border(1.5.dp, Brush.horizontalGradient(listOf(ElectricBlue, NeonCyan)), shape)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (listening) speech.stop() else startDictation() }) {
                if (listening) {
                    Icon(Icons.Default.Stop, contentDescription = "Detener dictado", tint = ErrorRed)
                } else {
                    Icon(Icons.Default.Mic, contentDescription = "Dictar", tint = NeonCyan)
                }
            }
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = {
                    Text(
                        if (listening) speechState.partial.ifBlank { "Escuchando…" } else "Escribe un mensaje",
                        color = TextSecondary
                    )
                },
                maxLines = 4,
                modifier = Modifier.weight(1f),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            val canSend = text.isNotBlank() && !sending
            IconButton(enabled = canSend, onClick = { if (onSend(text)) text = "" }) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Enviar",
                    tint = if (canSend) NeonCyan else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessageEntity) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(shape)
                .background(if (message.isUser) ElectricBlue else Color(0xFF132042))
                .border(
                    1.dp,
                    if (message.isUser) NeonCyan.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f),
                    shape
                )
                .padding(12.dp)
        ) {
            SelectionContainer { Text(message.text, color = TextPrimary, fontSize = 14.sp) }
        }
    }
}

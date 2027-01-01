package com.autoiajm.app.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.autoiajm.app.ui.ChatViewModel
import com.autoiajm.app.ui.components.ChatPanel
import com.autoiajm.app.ui.components.ModuleScaffold
import com.autoiajm.app.ui.theme.NeonCyan

@Composable
fun AssistantScreen(chat: ChatViewModel, onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val messages by chat.messages.collectAsState()
    val sending by chat.sending.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }

    ModuleScaffold(
        title = "Asistente",
        onBack = onBack,
        actions = {
            if (messages.isNotEmpty() && !sending) {
                IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Borrar conversación", tint = NeonCyan)
                }
            }
        }
    ) { padding ->
        ChatPanel(chat, onOpenSettings, Modifier.fillMaxSize().padding(padding).padding(16.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("¿Borrar la conversación?") },
            text = { Text("Se eliminarán todos los mensajes de este teléfono. Tu memoria no cambia.") },
            confirmButton = {
                TextButton(onClick = { chat.clear(); confirmClear = false }) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancelar") }
            }
        )
    }
}

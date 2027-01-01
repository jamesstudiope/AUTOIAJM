package com.autoiajm.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoiajm.app.app
import com.autoiajm.app.data.local.MemoryEntity
import com.autoiajm.app.ui.components.ModuleScaffold
import com.autoiajm.app.ui.components.Panel
import com.autoiajm.app.ui.theme.NeonCyan
import com.autoiajm.app.ui.theme.TextPrimary
import com.autoiajm.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun MemoryScreen(onBack: () -> Unit) {
    val app = LocalContext.current.app
    val dao = remember { app.database.memoryDao() }
    val memories by remember { dao.getAllMemories() }.collectAsState(initial = null)

    // 0 = memoria nueva.
    var editingId by rememberSaveable { mutableIntStateOf(0) }
    var title by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    fun resetForm() {
        editingId = 0
        title = ""
        content = ""
    }

    ModuleScaffold("Memoria", onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Panel {
                    Text(
                        "Lo que guardes aquí se envía a Gemini con cada mensaje del chat, " +
                            "para que el asistente lo tenga en cuenta. No guardes contraseñas.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Título") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Qué debo recordar") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = title.isNotBlank() && content.isNotBlank(),
                            onClick = {
                                val memory = MemoryEntity(editingId, title.trim(), content.trim())
                                app.scope.launch { dao.insertMemory(memory) }
                                resetForm()
                            }
                        ) { Text(if (editingId == 0) "Guardar" else "Guardar cambios") }
                        if (editingId != 0) {
                            OutlinedButton(onClick = ::resetForm) { Text("Cancelar") }
                        }
                    }
                }
            }
            if (memories?.isEmpty() == true) {
                item { Text("Todavía no has guardado nada.", color = TextSecondary) }
            }
            items(memories.orEmpty(), key = { it.id }) { memory ->
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(memory.title, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text(memory.content, color = TextSecondary)
                        }
                        IconButton(onClick = {
                            editingId = memory.id
                            title = memory.title
                            content = memory.content
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar ${memory.title}", tint = NeonCyan)
                        }
                        IconButton(onClick = {
                            if (editingId == memory.id) resetForm()
                            app.scope.launch { dao.deleteMemory(memory) }
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Borrar ${memory.title}", tint = NeonCyan)
                        }
                    }
                }
            }
        }
    }
}

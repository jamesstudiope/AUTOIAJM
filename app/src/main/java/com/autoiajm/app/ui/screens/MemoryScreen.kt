package com.autoiajm.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.autoiajm.app.asistente.AsistenteViewModel
import com.autoiajm.app.data.local.MemoryEntity
import com.autoiajm.app.ui.theme.*

@Composable
fun MemoryScreen(asistente: AsistenteViewModel) {
    val memorias by asistente.listaDeMemorias.collectAsState(initial = null)
    var agregando by rememberSaveable { mutableStateOf(false) }
    var porBorrar by remember { mutableStateOf<MemoryEntity?>(null) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Detalle("Lo que guardes aquí lo usaré al responderte. También puedes decirme «recuerda que…» en el chat.")
        Spacer(Modifier.height(10.dp))
        Button(onClick = { agregando = true }, Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Agregar recuerdo")
        }
        Spacer(Modifier.height(12.dp))
        if (memorias?.isEmpty() == true) Detalle("Todavía no hay recuerdos.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(memorias.orEmpty(), key = { it.id }) { memoria ->
                Tarjeta(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            if (memoria.title.isNotBlank()) Titulo(memoria.title)
                            if (memoria.content.isNotBlank()) Detalle(memoria.content)
                        }
                        IconButton(onClick = { porBorrar = memoria }) {
                            Icon(Icons.Default.Delete, "Borrar recuerdo", tint = TextSecondary)
                        }
                    }
                }
            }
        }
    }

    if (agregando) {
        NuevoRecuerdo(
            alGuardar = { titulo, texto ->
                asistente.recordar(titulo, texto)
                agregando = false
            },
            alCerrar = { agregando = false }
        )
    }
    porBorrar?.let { memoria ->
        AlertDialog(
            onDismissRequest = { porBorrar = null },
            title = { Text("¿Borrar este recuerdo?") },
            text = { Text(memoria.title.ifBlank { memoria.content }) },
            confirmButton = {
                TextButton(onClick = {
                    asistente.olvidar(memoria)
                    porBorrar = null
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { porBorrar = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun NuevoRecuerdo(alGuardar: (String, String) -> Unit, alCerrar: () -> Unit) {
    var titulo by rememberSaveable { mutableStateOf("") }
    var texto by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Nuevo recuerdo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(titulo, { titulo = it }, label = { Text("Título") }, singleLine = true)
                OutlinedTextField(texto, { texto = it }, label = { Text("Detalle") }, maxLines = 4)
            }
        },
        confirmButton = {
            TextButton(onClick = { alGuardar(titulo, texto) }, enabled = titulo.isNotBlank() || texto.isNotBlank()) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } }
    )
}

package com.autoiajm.app.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun AssistantScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("autoiajm_prefs", Context.MODE_PRIVATE)
    }
    val apiKey = remember { prefs.getString("gemini_api_key", "").orEmpty() }

    var prompt by remember { mutableStateOf("") }
    var reply by remember {
        mutableStateOf(
            if (apiKey.isBlank()) {
                "No hay clave guardada. Abre Configuración y Permisos para pegar tu Gemini API Key."
            } else {
                "Clave detectada. Listo para conectar la llamada a Gemini."
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Asistente AUTOIAJM")
        Text(reply)
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Escribe un mensaje") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (apiKey.isBlank()) {
                    reply = "Falta la API key en Configuración y Permisos."
                } else if (prompt.isNotBlank()) {
                    reply = "Enviado (pendiente conectar servicio): $prompt"
                }
            }) {
                Text("Enviar")
            }
            OutlinedButton(onClick = onBack) {
                Text("Volver")
            }
        }
    }
}

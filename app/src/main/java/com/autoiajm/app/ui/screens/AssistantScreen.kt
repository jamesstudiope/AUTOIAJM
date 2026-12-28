package com.autoiajm.app.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun AssistantScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember {
        context.getSharedPreferences("autoiajm_prefs", Context.MODE_PRIVATE)
    }
    val apiKey = remember { prefs.getString("gemini_api_key", "").orEmpty().trim() }

    var prompt by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var reply by remember {
        mutableStateOf(
            if (apiKey.isBlank()) {
                "No hay clave guardada. Abre Configuración y Permisos para pegar tu Gemini API Key."
            } else {
                "Clave detectada. Escribe un mensaje para probar Gemini."
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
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
            Button(
                enabled = !isLoading,
                onClick = {
                    if (apiKey.isBlank()) {
                        reply = "Falta la API key en Configuración y Permisos."
                    } else if (prompt.isNotBlank()) {
                        val userText = prompt.trim()
                        prompt = ""
                        isLoading = true
                        reply = "Pensando..."
                        scope.launch {
                            reply = callGeminiApi(apiKey, userText)
                            isLoading = false
                        }
                    }
                }
            ) {
                Text(if (isLoading) "Enviando..." else "Enviar")
            }
            OutlinedButton(onClick = onBack) {
                Text("Volver")
            }
        }
        if (isLoading) {
            CircularProgressIndicator()
        }
    }
}

private suspend fun callGeminiApi(apiKey: String, prompt: String): String =
    withContext(Dispatchers.IO) {
        try {
            val endpoint =
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
                connectTimeout = 15000
                readTimeout = 30000
            }

            val body = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    )
                )
            }

            OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream.bufferedReader().use { it.readText() }

            if (code in 200..299) {
                val json = JSONObject(raw)
                json.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
            } else {
                "Error HTTP $code: $raw"
            }
        } catch (e: Exception) {
            "Error de conexión: ${e.message}"
        }
    }

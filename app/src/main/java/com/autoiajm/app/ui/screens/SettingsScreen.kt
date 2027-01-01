package com.autoiajm.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.autoiajm.app.BuildConfig
import com.autoiajm.app.asistente.AsistenteViewModel
import com.autoiajm.app.data.remote.ErrorGemini
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(asistente: AsistenteViewModel) {
    val context = LocalContext.current
    val alcance = rememberCoroutineScope()
    var clave by remember { mutableStateOf(asistente.ajustes.clave) }
    var visible by remember { mutableStateOf(false) }
    var probando by remember { mutableStateOf(false) }
    var estado by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("Clave de Gemini")
        Detalle("Se guarda solo en este celular. Cada persona usa la suya.")
        OutlinedTextField(
            value = clave,
            onValueChange = {
                clave = it
                estado = ""
            },
            label = { Text("Pega tu clave aquí") },
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        if (visible) "Ocultar clave" else "Ver clave"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                probando = true
                alcance.launch {
                    estado = try {
                        asistente.ajustes.clave = clave
                        asistente.probarClave(clave.trim())
                        "¡Funciona! Ya puedes usar todo."
                    } catch (e: ErrorGemini) {
                        "Se guardó, pero no funcionó: ${e.message}"
                    } finally {
                        probando = false
                    }
                }
            },
            enabled = clave.isNotBlank() && !probando,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (probando) "Probando…" else "Guardar y probar") }
        if (estado.isNotEmpty()) Tarjeta(Modifier.fillMaxWidth()) { Text(estado) }
        OutlinedButton(
            onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                } catch (_: ActivityNotFoundException) {
                    estado = "Abre aistudio.google.com/apikey en tu navegador."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Conseguir una clave gratis") }
        Detalle("Lo que escribes y las imágenes que eliges se envían a Gemini, de Google, para poder responderte.")
        Detalle("Versión ${BuildConfig.VERSION_NAME}")
    }
}

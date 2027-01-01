package com.autoiajm.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.autoiajm.app.app
import com.autoiajm.app.data.local.AppPreferences
import com.autoiajm.app.data.remote.Content
import com.autoiajm.app.data.remote.GeminiException
import com.autoiajm.app.data.remote.Part
import com.autoiajm.app.services.AutoIajmAccessibilityService
import com.autoiajm.app.services.FloatingBubbleService
import com.autoiajm.app.ui.components.ErrorText
import com.autoiajm.app.ui.components.ModuleScaffold
import com.autoiajm.app.ui.components.Panel
import com.autoiajm.app.ui.theme.SuccessGreen
import com.autoiajm.app.ui.theme.TextPrimary
import com.autoiajm.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val preferences = app.preferences
    val scope = rememberCoroutineScope()

    // La clave no se guarda en el estado de la actividad, solo en las preferencias privadas.
    var apiKey by remember { mutableStateOf(preferences.apiKey.value) }
    var model by rememberSaveable { mutableStateOf(preferences.model.value) }
    var testing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val accessibility by AutoIajmAccessibilityService.instance.collectAsState()
    val bubbleRunning by FloatingBubbleService.running.collectAsState()
    var canOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    LifecycleResumeEffect(Unit) {
        canOverlay = Settings.canDrawOverlays(context)
        onPauseOrDispose { }
    }

    val packageUri = Uri.parse("package:${context.packageName}")
    fun openOverlaySettings() =
        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri))

    ModuleScaffold("Ajustes", onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Panel {
                Text("Gemini", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Clave de API") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Modelo") },
                    supportingText = { Text("Recomendado: ${AppPreferences.DEFAULT_MODEL}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !testing && apiKey.isNotBlank(),
                    onClick = {
                        preferences.saveGemini(apiKey, model)
                        apiKey = preferences.apiKey.value
                        model = preferences.model.value
                        testing = true
                        status = null
                        error = null
                        scope.launch {
                            try {
                                app.gemini.generate(
                                    listOf(Content(listOf(Part(text = "Responde solo: OK")), "user"))
                                )
                                status = "Clave guardada. Gemini responde correctamente."
                            } catch (e: GeminiException) {
                                error = "Datos guardados, pero la prueba falló. ${e.message}"
                            } finally {
                                testing = false
                            }
                        }
                    }
                ) { Text(if (testing) "Probando…" else "Guardar y probar") }
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(API_KEY_URL)))
                    }.onFailure { error = "Abre $API_KEY_URL en un navegador." }
                }) { Text("Conseguir una clave") }
                status?.let { Text(it, color = SuccessGreen) }
                error?.let { ErrorText(it) }
            }

            Panel {
                Text("Permisos", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                PermissionRow("Accesibilidad", "Para ejecutar tareas en otras apps.", accessibility != null) {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                PermissionRow("Superposición", "Para la burbuja y abrirse con la voz.", canOverlay, ::openOverlaySettings)
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
                }) { Text("Información de la app") }
            }

            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Burbuja flotante", color = TextPrimary)
                        Text(
                            "Abre AUTOIAJM desde cualquier app.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = bubbleRunning,
                        onCheckedChange = { enable ->
                            when {
                                !enable -> FloatingBubbleService.stop(context)
                                canOverlay -> FloatingBubbleService.start(context)
                                else -> openOverlaySettings()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, purpose: String, granted: Boolean, onOpen: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary)
            Text(purpose, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        if (granted) {
            Text("Activado", color = SuccessGreen)
        } else {
            OutlinedButton(onClick = onOpen) { Text("Activar") }
        }
    }
}

private const val API_KEY_URL = "https://aistudio.google.com/apikey"

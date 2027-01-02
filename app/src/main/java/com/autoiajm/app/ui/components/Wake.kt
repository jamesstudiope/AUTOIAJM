package com.autoiajm.app.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.autoiajm.app.app
import com.autoiajm.app.assistant.hasContactsPermission
import com.autoiajm.app.services.AutoIajmAccessibilityService
import com.autoiajm.app.services.VoiceWakeController
import com.autoiajm.app.services.VoiceWakeService
import com.autoiajm.app.ui.theme.*

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, color = TextSecondary, style = MaterialTheme.typography.bodySmall, modifier = modifier)
}

/** Devuelve una función que pide los permisos y enciende la palabra clave. */
@Composable
fun rememberWakeStarter(onError: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    return rememberPermissionRequest(Manifest.permission.RECORD_AUDIO, includeNotifications = true) { granted ->
        val error = when {
            !granted -> "Falta el permiso de micrófono."
            !context.app.speech.isRecognitionAvailable -> "Este teléfono no tiene un servicio de reconocimiento de voz."
            !VoiceWakeController.start(context) -> "Android no permitió iniciar la escucha."
            else -> null
        }
        context.app.preferences.wakeEnabled = error == null
        onError(error)
    }
}

/** Enciende la palabra clave y muestra lo que falta para que funcione fuera de la app. */
@Composable
fun WakePanel() {
    val context = LocalContext.current
    val running by VoiceWakeService.running.collectAsState()
    val problem by VoiceWakeService.problem.collectAsState()
    val lastHeard by VoiceWakeService.lastHeard.collectAsState()
    var error by remember { mutableStateOf<String?>(null) }
    var batteryFree by remember { mutableStateOf(context.isBatteryFree()) }
    var canOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val start = rememberWakeStarter { error = it }
    LifecycleResumeEffect(Unit) {
        batteryFree = context.isBatteryFree()
        canOverlay = Settings.canDrawOverlays(context)
        onPauseOrDispose { }
    }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Responder fuera de la app", color = TextPrimary, modifier = Modifier.weight(1f))
            Switch(
                checked = running,
                onCheckedChange = {
                    if (it) {
                        start()
                    } else {
                        context.app.preferences.wakeEnabled = false
                        VoiceWakeController.stop(context)
                    }
                },
                modifier = Modifier.semantics { contentDescription = "Activar palabra clave" }
            )
        }
        Hint("Di «Oye James» u «Hola auto» y empiezo a conversar, aunque estés en otra app o con la pantalla apagada.")
        (error ?: problem.takeIf { running })?.let { ErrorText(it) }
        if (running) {
            if (lastHeard.isNotEmpty()) Text("Lo último que oí: «$lastHeard»", color = SuccessGreen)
            if (!batteryFree) {
                Step("Para que el teléfono no me apague:", "Permitir en segundo plano") {
                    @SuppressLint("BatteryLife") // La app no se reparte por Play Store.
                    val request = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, context.packageUri())
                    context.startActivity(request)
                }
            }
            if (!canOverlay) {
                Step("Para abrir apps cuando me lo pidas fuera de aquí:", "Permitir superposición") {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, context.packageUri()))
                }
            }
            if (Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)) {
                Step(
                    "En Xiaomi, Redmi y POCO, entra además a la información de la app, activa «Inicio automático», " +
                        "en «Ahorro de batería» elige «Sin restricciones» y en «Otros permisos» permite abrir " +
                        "ventanas en segundo plano.",
                    "Información de la app"
                ) {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, context.packageUri()))
                }
            }
        }
        Hint(
            "Mantiene el micrófono activo y gasta más batería. En algunos teléfonos suena un aviso cada vez " +
                "que se reinicia la escucha."
        )
    }
}

/** Ejemplos de órdenes y los permisos que necesitan. */
@Composable
fun OrdersPanel() {
    val context = LocalContext.current
    val accessibility by AutoIajmAccessibilityService.instance.collectAsState()
    var contacts by remember { mutableStateOf(hasContactsPermission(context)) }
    val askContacts = rememberPermissionRequest(Manifest.permission.READ_CONTACTS) { contacts = it }

    Panel {
        Text("Pídeme que haga cosas", color = TextPrimary)
        Hint("«Abre YouTube», «Pon una alarma a las 7», «Dile a mamá por WhatsApp que ya llego».")
        Hint("Antes de enviar un mensaje te lo leo y espero tu «sí».")
        if (!contacts) {
            Step("Para escribir a alguien por su nombre:", "Permitir contactos", askContacts)
        }
        if (accessibility == null) {
            Step(
                "Para tocar «Enviar» y hacer tareas en otras apps por ti. Si sale como «Ajuste restringido», ve a la " +
                    "información de la app → menú ⋮ → Permitir ajustes restringidos:",
                "Activar Accesibilidad"
            ) { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
    }
}

@Composable
private fun Step(reason: String, button: String, onClick: () -> Unit) {
    Hint(reason)
    OutlinedButton(onClick = onClick) { Text(button) }
}

private fun Context.packageUri(): Uri = Uri.parse("package:$packageName")

private fun Context.isBatteryFree(): Boolean =
    getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

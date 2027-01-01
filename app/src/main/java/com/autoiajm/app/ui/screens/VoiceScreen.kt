package com.autoiajm.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.autoiajm.app.asistente.AsistenteViewModel
import com.autoiajm.app.asistente.Voz
import com.autoiajm.app.services.VoiceWakeController
import com.autoiajm.app.services.VoiceWakeService
import com.autoiajm.app.ui.theme.*

@Composable
fun VoiceScreen(asistente: AsistenteViewModel) {
    val context = LocalContext.current
    var pregunta by rememberSaveable { mutableStateOf("") }
    var respuesta by rememberSaveable { mutableStateOf("") }
    var hablando by remember { mutableStateOf(false) }
    var enVoz by remember { mutableStateOf(asistente.ajustes.respuestaEnVoz) }

    val voz = remember {
        Voz(context) {
            hablando = false
            VoiceWakeController.reanudar(context)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            voz.cerrar()
            VoiceWakeController.reanudar(context)
        }
    }

    val escuchar = rememberLauncherForActivityResult(StartActivityForResult()) { resultado ->
        val oido = resultado.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        if (resultado.resultCode != Activity.RESULT_OK || oido.isBlank()) {
            VoiceWakeController.reanudar(context)
            return@rememberLauncherForActivityResult
        }
        pregunta = oido
        respuesta = ""
        asistente.enviar(oido) { texto ->
            respuesta = texto
            if (asistente.ajustes.respuestaEnVoz) {
                hablando = true
                voz.decir(texto)
            } else {
                VoiceWakeController.reanudar(context)
            }
        }
    }

    fun empezar() {
        voz.callar()
        hablando = false
        VoiceWakeController.pausar(context) // El micrófono solo lo puede usar uno a la vez.
        try {
            escuchar.launch(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-PE")
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Te escucho…")
            )
        } catch (_: ActivityNotFoundException) {
            respuesta = "Tu celular no tiene reconocimiento de voz. Instala la app de Google desde Play Store."
            VoiceWakeController.reanudar(context)
        }
    }

    LaunchedEffect(asistente.escucharAlAbrir) {
        if (asistente.escucharAlAbrir) {
            asistente.escucharAlAbrir = false
            empezar()
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FilledIconButton(
            onClick = {
                if (hablando) {
                    voz.callar()
                    hablando = false
                    VoiceWakeController.reanudar(context)
                } else {
                    empezar()
                }
            },
            enabled = !asistente.pensando,
            modifier = Modifier.padding(top = 16.dp).size(120.dp),
            shape = CircleShape
        ) {
            Icon(
                if (hablando) Icons.Default.Stop else Icons.Default.Mic,
                if (hablando) "Callar" else "Hablar",
                Modifier.size(56.dp)
            )
        }
        Text(
            when {
                asistente.pensando -> "Pensando…"
                hablando -> "Toca para callar"
                else -> "Toca y habla"
            },
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        if (pregunta.isNotEmpty()) Tarjeta(Modifier.fillMaxWidth(), ElectricBlue) {
            Detalle("Te escuché")
            Text(pregunta)
        }
        if (respuesta.isNotEmpty()) Tarjeta(Modifier.fillMaxWidth()) {
            Detalle("Respuesta")
            Text(respuesta)
        }
        Opcion("Responder en voz alta", null, enVoz) {
            enVoz = it
            asistente.ajustes.respuestaEnVoz = it
            if (!it) voz.callar()
        }
        PalabraClave()
    }
}

/** Interruptor de VoiceWakeService: la app escucha aunque esté en segundo plano. */
@Composable
private fun PalabraClave() {
    val context = LocalContext.current
    var aviso by remember { mutableStateOf("") }

    fun encender() {
        aviso = when {
            !SpeechRecognizer.isRecognitionAvailable(context) -> "Tu celular no tiene reconocimiento de voz."
            !VoiceWakeController.hasRequiredPermissions(context) -> "Falta el permiso del micrófono o de avisos."
            !Settings.canDrawOverlays(context) -> {
                abrirPermisoDeVentana(context)
                "Activa AUTOIAJM en «Mostrar sobre otras apps», vuelve y enciéndelo otra vez."
            }
            VoiceWakeController.encender(context) -> ""
            else -> "Android no dejó empezar a escuchar. Intenta otra vez."
        }
    }

    val permisos = rememberLauncherForActivityResult(RequestMultiplePermissions()) { encender() }
    Opcion(
        "Activar diciendo «Oye James»",
        "Escucha todo el tiempo mientras esté encendido y gasta más batería. Verás un aviso fijo arriba.",
        VoiceWakeService.activo
    ) { prender ->
        when {
            !prender -> {
                VoiceWakeController.stop(context)
                aviso = ""
            }
            VoiceWakeController.hasRequiredPermissions(context) -> encender()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                permisos.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
            else -> permisos.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        }
    }
    if (aviso.isNotEmpty()) Text(aviso, color = MaterialTheme.colorScheme.error)
}

private fun abrirPermisoDeVentana(context: Context) = context.startActivity(
    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", context.packageName, null))
)

@Composable
private fun Opcion(nombre: String, detalle: String?, encendida: Boolean, alCambiar: (Boolean) -> Unit) =
    Tarjeta(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Titulo(nombre)
                if (detalle != null) Detalle(detalle)
            }
            Spacer(Modifier.width(12.dp))
            Switch(encendida, alCambiar)
        }
    }

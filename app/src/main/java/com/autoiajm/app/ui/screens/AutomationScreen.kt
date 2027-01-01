package com.autoiajm.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.autoiajm.app.asistente.AsistenteViewModel
import com.autoiajm.app.ui.theme.*

private val ejemplos = listOf(
    Icons.Default.Alarm to "Pon una alarma a las 7 de la mañana",
    Icons.Default.Timer to "Pon un temporizador de 10 minutos",
    Icons.Default.Apps to "Abre YouTube",
    Icons.Default.Map to "Muéstrame farmacias cerca en el mapa",
    Icons.AutoMirrored.Filled.Chat to "Escribe un WhatsApp que diga que ya llego",
    Icons.Default.Event to "Anota una cita con el dentista mañana a las 4 de la tarde"
)

@Composable
fun AutomationScreen(asistente: AsistenteViewModel) {
    var texto by rememberSaveable { mutableStateOf("") }
    var inicio by rememberSaveable { mutableIntStateOf(-1) } // Dónde empieza lo que se pidió en esta pantalla.

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        val hechos = if (inicio < 0) emptyList() else asistente.mensajes.drop(inicio)
        if (hechos.isEmpty()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Detalle("Dime qué hacer en tu celular o toca un ejemplo. En llamadas y mensajes, tú das el último toque.")
                ejemplos.forEach { (icono, ejemplo) ->
                    Tarjeta(Modifier.fillMaxWidth(), onClick = { texto = ejemplo }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icono, contentDescription = null, tint = NeonCyan)
                            Spacer(Modifier.width(12.dp))
                            Text(ejemplo)
                        }
                    }
                }
            }
        } else {
            Conversacion(hechos, asistente.pensando, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        CasillaDeMensaje(
            texto = texto,
            alCambiar = { texto = it },
            alEnviar = {
                if (inicio !in 0..asistente.mensajes.size) inicio = asistente.mensajes.size
                asistente.enviar(texto)
                texto = ""
            },
            ayuda = "¿Qué hago por ti?",
            activa = !asistente.pensando
        )
    }
}

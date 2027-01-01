package com.autoiajm.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.autoiajm.app.asistente.AsistenteViewModel
import com.autoiajm.app.ui.theme.*

@Composable
fun HomeScreen(asistente: AsistenteViewModel, abrir: (String) -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }
    val casilla = remember { FocusRequester() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (asistente.mensajes.isEmpty() && !asistente.pensando) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Saludo()
                if (asistente.ajustes.clave.isEmpty()) {
                    Tarjeta(borde = Color(0xFFFFB300), onClick = { abrir("settings") }) {
                        Titulo("Falta tu clave de Gemini")
                        Detalle("Es gratis y sin ella no puedo responder. Toca aquí para ponerla.")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Acceso("Preguntar", Icons.Default.ChatBubbleOutline, NeonCyan) { casilla.requestFocus() }
                    Acceso("Hacer tarea", Icons.Default.Bolt, Color(0xFFFFD600)) { abrir("automation") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Acceso("Buscar info", Icons.Default.Search, Color(0xFF5C9DFF)) {
                        texto = "Busca en internet "
                        casilla.requestFocus()
                    }
                    Acceso("Optimizar", Icons.Default.RocketLaunch, SuccessGreen) { abrir("optimize") }
                }
            }
        } else {
            TextButton(
                onClick = asistente::borrarConversacion,
                enabled = !asistente.pensando,
                modifier = Modifier.align(Alignment.End)
            ) { Text("Empezar de nuevo") }
            Conversacion(asistente.mensajes, asistente.pensando, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        CasillaDeMensaje(
            texto = texto,
            alCambiar = { texto = it },
            alEnviar = {
                asistente.enviar(texto)
                texto = ""
            },
            ayuda = "Escribe tu mensaje",
            activa = !asistente.pensando,
            modifier = Modifier.focusRequester(casilla),
            alHablar = { abrir("voice") }
        )
    }
}

@Composable
private fun Saludo() = Tarjeta(Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.SmartToy, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(44.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Titulo("¡Hola! 👋")
            Detalle("Soy tu asistente. ¿En qué te ayudo hoy?")
        }
    }
}

@Composable
private fun RowScope.Acceso(nombre: String, icono: ImageVector, color: Color, alTocar: () -> Unit) =
    Tarjeta(Modifier.weight(1f), color, alTocar) {
        Icon(icono, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(8.dp))
        Titulo(nombre)
    }

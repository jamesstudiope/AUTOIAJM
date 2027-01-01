package com.autoiajm.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.autoiajm.app.asistente.Mensaje
import com.autoiajm.app.ui.theme.*

@Composable
fun Tarjeta(
    modifier: Modifier = Modifier,
    borde: Color = NeonCyan,
    onClick: (() -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    val forma = RoundedCornerShape(18.dp)
    val colores = CardDefaults.cardColors(containerColor = Color(0xFF0B1530), contentColor = TextPrimary)
    val linea = BorderStroke(1.dp, borde.copy(alpha = 0.45f))
    if (onClick == null) {
        Card(modifier, forma, colores, border = linea) { Column(Modifier.padding(14.dp), content = contenido) }
    } else {
        Card(onClick, modifier, shape = forma, colors = colores, border = linea) {
            Column(Modifier.padding(14.dp), content = contenido)
        }
    }
}

@Composable
fun Titulo(texto: String) = Text(texto, color = TextPrimary, fontWeight = FontWeight.Bold)

@Composable
fun Detalle(texto: String) = Text(texto, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)

@Composable
fun Conversacion(mensajes: List<Mensaje>, pensando: Boolean, modifier: Modifier = Modifier) {
    val lista = rememberLazyListState()
    LaunchedEffect(mensajes.size, pensando) {
        val ultimo = mensajes.size - 1 + if (pensando) 1 else 0
        if (ultimo >= 0) lista.animateScrollToItem(ultimo)
    }
    LazyColumn(modifier.fillMaxWidth(), lista, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(mensajes) { Burbuja(it) }
        if (pensando) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), NeonCyan, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Detalle("Pensando…")
                }
            }
        }
    }
}

@Composable
private fun Burbuja(mensaje: Mensaje) {
    val aviso = mensaje.esAviso && !mensaje.esUsuario
    val forma = RoundedCornerShape(16.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .align(if (mensaje.esUsuario) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = maxWidth * 0.86f)
                .clip(forma)
                .background(if (mensaje.esUsuario) ElectricBlue else Color(0xFF132042))
                .border(1.dp, if (aviso) Color(0xFFFFB300) else Color.White.copy(alpha = 0.12f), forma)
                .padding(12.dp)
        ) {
            SelectionContainer { Text(mensaje.texto, color = TextPrimary) }
        }
    }
}

/** Casilla de una línea que crece si el texto es largo. [alHablar] muestra el micrófono. */
@Composable
fun CasillaDeMensaje(
    texto: String,
    alCambiar: (String) -> Unit,
    alEnviar: () -> Unit,
    ayuda: String,
    activa: Boolean,
    modifier: Modifier = Modifier,
    alHablar: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = texto,
        onValueChange = alCambiar,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(ayuda, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = alHablar?.let {
            { IconButton(onClick = it) { Icon(Icons.Default.Mic, "Hablar", tint = NeonCyan) } }
        },
        trailingIcon = {
            IconButton(onClick = alEnviar, enabled = activa && texto.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, "Enviar")
            }
        },
        maxLines = 4,
        shape = RoundedCornerShape(26.dp),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { if (activa) alEnviar() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = DarkNavySurface,
            unfocusedContainerColor = DarkNavySurface,
            unfocusedBorderColor = ElectricBlue,
            focusedTrailingIconColor = NeonCyan,
            unfocusedTrailingIconColor = NeonCyan
        )
    )
}

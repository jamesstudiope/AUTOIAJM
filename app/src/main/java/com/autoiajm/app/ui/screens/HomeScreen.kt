package com.autoiajm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoiajm.app.app
import com.autoiajm.app.services.AutoIajmAccessibilityService
import com.autoiajm.app.services.VoiceWakeService
import com.autoiajm.app.ui.ChatViewModel
import com.autoiajm.app.ui.components.ChatPanel
import com.autoiajm.app.ui.components.RobotFace
import com.autoiajm.app.ui.components.rememberWakeStarter
import com.autoiajm.app.ui.navigation.Routes
import com.autoiajm.app.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    chat: ChatViewModel,
    onNavigate: (String) -> Unit
) {
    val app = LocalContext.current.app
    val apiKey by app.preferences.apiKey.collectAsState()
    val accessibility by AutoIajmAccessibilityService.instance.collectAsState()
    val wakeRunning by VoiceWakeService.running.collectAsState()

    Row(modifier = Modifier.fillMaxSize().background(DeepVoidBlack).safeDrawingPadding()) {
        SideNavRail(onNavigate = onNavigate)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Con el teclado abierto, el espacio es para la conversación.
            if (!WindowInsets.isImeVisible) {
                RobotGreetingHeader(onTalk = {
                    app.talkRequested.value = true
                    onNavigate(Routes.VOICE)
                })

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionCard("Hablar", Icons.Default.Mic, NeonCyan) { onNavigate(Routes.VOICE) }
                    QuickActionCard("Tarea", Icons.Default.Bolt, Color(0xFFFFD600)) { onNavigate(Routes.AUTOMATION) }
                    QuickActionCard("Pantalla", Icons.Default.Visibility, ElectricBlue) { onNavigate(Routes.VISION) }
                    QuickActionCard("Recordar", Icons.Default.Memory, NeonCyan) { onNavigate(Routes.MEMORY) }
                }
            }

            if (!wakeRunning && apiKey.isNotBlank() && !WindowInsets.isImeVisible) {
                // Se completa en la pantalla de voz, donde se ve qué más necesita el teléfono.
                val startWake = rememberWakeStarter { onNavigate(Routes.VOICE) }
                OutlinedButton(onClick = startWake, modifier = Modifier.fillMaxWidth()) {
                    Text("Activar «Oye James» fuera de la app")
                }
            }

            ChatPanel(
                chat = chat,
                onOpenSettings = { onNavigate(Routes.SETTINGS) },
                modifier = Modifier.weight(1f)
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusBadge(if (apiKey.isBlank()) "Sin clave" else "Clave guardada", Icons.Default.Key, apiKey.isNotBlank())
                StatusBadge("Auto", Icons.Default.Bolt, accessibility != null)
                StatusBadge("Oye James", Icons.Default.Mic, wakeRunning)
            }
        }
    }
}

@Composable
private fun SideNavRail(onNavigate: (String) -> Unit) {
    Column(
        modifier = Modifier
            .width(84.dp)
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF060E24), Color(0xFF030712)))
            )
            .border(width = 1.dp, color = NeonCyan.copy(alpha = 0.2f))
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.WorkspacePremium,
            contentDescription = "AUTOIAJM",
            tint = NeonCyan,
            modifier = Modifier.size(36.dp)
        )
        // En dp: con la letra grande del teléfono, el nombre no cabría en la barra.
        val nameSize = with(LocalDensity.current) { 13.dp.toSp() }
        Text("AUTOIAJM", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = nameSize, maxLines = 1)
        Text("Tu Asistente", color = NeonCyan, fontSize = 9.sp)

        Spacer(modifier = Modifier.height(20.dp))

        val items = listOf(
            Triple("Inicio", Icons.Default.Home, Routes.HOME),
            Triple("Asistente", Icons.AutoMirrored.Filled.Chat, Routes.ASSISTANT),
            Triple("Visión", Icons.Default.Visibility, Routes.VISION),
            Triple("Auto", Icons.Default.Bolt, Routes.AUTOMATION),
            Triple("Memoria", Icons.Default.Memory, Routes.MEMORY),
            Triple("Voz", Icons.Default.Mic, Routes.VOICE),
            Triple("Ajustes", Icons.Default.Settings, Routes.SETTINGS)
        )

        items.forEach { (label, icon, route) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onNavigate(route) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, contentDescription = label, tint = NeonCyan, modifier = Modifier.size(22.dp))
                Text(label, color = TextPrimary, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun RobotGreetingHeader(onTalk: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(listOf(Color(0xFF0B1E4D), Color(0xFF140D33)))
            )
            .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .clickable(onClickLabel = "Conversar", onClick = onTalk)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RobotFace(size = 64.dp)
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text("¡Hola! 👋", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                "Soy AUTOIAJM, tu asistente. Tócame y conversamos.",
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun RowScope.QuickActionCard(
    title: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(GlassPanelColor)
            .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(title, color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun StatusBadge(label: String, icon: ImageVector, active: Boolean) {
    val color = if (active) SuccessGreen else TextSecondary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(DarkNavySurface)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = if (active) "Activado" else "Desactivado",
            tint = color,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, color = TextPrimary, fontSize = 10.sp)
    }
}

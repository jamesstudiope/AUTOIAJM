package com.autoiajm.app.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoiajm.app.ui.theme.*

@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit
) {
    var messageText by remember { mutableStateOf("") }
    val chatMessages = remember {
        mutableStateListOf(
            ChatMessage("Aquí tienes algunas recomendaciones:\n✓ Revisar el clima en Lima (se espera lluvia).\n✓ Avanzar en tu proyecto AUTOIAJM.\n✓ Ver tus pendientes y organizar tu día.", false),
            ChatMessage("¿Qué puedo hacer hoy?", true),
            ChatMessage("¡Listo! Te recordaré: \"Revisar el techo\" a las 8:00 PM. ¿Quieres que te avise con una notificación?", false)
        )
    }

    Row(modifier = Modifier.fillMaxSize().background(DeepVoidBlack)) {
        // Futuristic Side Navigation Rail
        SideNavRail(onNavigate = onNavigate)

        // Main Workspace
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(16.dp)
        ) {
            // Top Robot Banner & Greeting Bubble
            RobotGreetingHeader()

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Action Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard("Preguntar", Icons.Default.ChatBubbleOutline, NeonCyan) { onNavigate("assistant") }
                QuickActionCard("Hacer tarea", Icons.Default.Bolt, Color(0xFFFFD600)) { onNavigate("automation") }
                QuickActionCard("Buscar info", Icons.Default.Search, ElectricBlue) { onNavigate("assistant") }
                QuickActionCard("Optimizar", Icons.Default.RocketLaunch, NeonCyan) { onNavigate("settings") }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Chat History Panel
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(GlassPanelColor)
                    .border(1.dp, NeonCyan.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(chatMessages) { msg ->
                    ChatBubble(msg)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(DarkNavySurface)
                    .border(1.5.dp, Brush.horizontalGradient(listOf(ElectricBlue, NeonCyan)), RoundedCornerShape(30.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onNavigate("voice") }) {
                    Icon(Icons.Default.Mic, contentDescription = "Voz", tint = NeonCyan)
                }
                TextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    placeholder = { Text("Escribe o habla con AUTOIAJM...", color = TextSecondary) },
                    modifier = Modifier.weight(1f),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                IconButton(onClick = {
                    if (messageText.isNotBlank()) {
                        chatMessages.add(ChatMessage(messageText, true))
                        messageText = ""
                    }
                }) {
                    Icon(Icons.Default.Send, contentDescription = "Enviar", tint = NeonCyan)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Status Footer Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusBadge("Modo Pro", Icons.Default.Bolt, Color(0xFFFFD600))
                StatusBadge("IA Avanzada", Icons.Default.Psychology, CyberViolet)
                StatusBadge("En Línea", Icons.Default.SignalCellularAlt, SuccessGreen)
            }
        }
    }
}

@Composable
private fun SideNavRail(onNavigate: (String) -> Unit) {
    Column(
        modifier = Modifier
            .width(110.dp)
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF060E24), Color(0xFF030712)))
            )
            .border(width = 1.dp, color = NeonCyan.copy(alpha = 0.2f))
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.WorkspacePremium,
            contentDescription = "AUTOIAJM",
            tint = NeonCyan,
            modifier = Modifier.size(36.dp)
        )
        Text("AUTOIAJM", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text("Tu Asistente", color = NeonCyan, fontSize = 9.sp)

        Spacer(modifier = Modifier.height(20.dp))

        val items = listOf(
            Triple("Inicio", Icons.Default.Home, "home"),
            Triple("Asistente", Icons.Default.Chat, "assistant"),
            Triple("Visión", Icons.Default.Visibility, "vision"),
            Triple("Auto", Icons.Default.Bolt, "automation"),
            Triple("Memoria", Icons.Default.Memory, "memory"),
            Triple("Voz", Icons.Default.Mic, "voice"),
            Triple("Ajustes", Icons.Default.Settings, "settings")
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
private fun RobotGreetingHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(listOf(Color(0xFF0B1E4D), Color(0xFF140D33)))
            )
            .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .shadow(16.dp, CircleShape, ambientColor = NeonCyan, spotColor = NeonCyan)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(NeonCyan, ElectricBlue, DeepVoidBlack))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.SmartToy, contentDescription = "Robot AUTOIAJM", tint = Color.White, modifier = Modifier.size(38.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text("¡Hola! 👋", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                "Soy AUTOIAJM, tu asistente inteligente. ¿En qué puedo ayudarte hoy?",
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
private fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (message.isUser) ElectricBlue else Color(0xFF132042)
                )
                .border(
                    1.dp,
                    if (message.isUser) NeonCyan.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f),
                    RoundedCornerShape(16.dp)
                )
                .padding(12.dp)
        ) {
            Text(message.text, color = TextPrimary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun StatusBadge(label: String, icon: ImageVector, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(DarkNavySurface)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(12.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, color = TextPrimary, fontSize = 10.sp)
    }
}

data class ChatMessage(val text: String, val isUser: Boolean)

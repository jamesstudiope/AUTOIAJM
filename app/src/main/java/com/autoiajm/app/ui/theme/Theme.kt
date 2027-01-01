package com.autoiajm.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val DeepVoidBlack = Color(0xFF040814)
val DarkNavySurface = Color(0xFF0A1229)
val GlassPanelColor = Color(0xFF0F1B3D).copy(alpha = 0.65f)
val ElectricBlue = Color(0xFF0066FF)
val NeonCyan = Color(0xFF00E5FF)
val CyberViolet = Color(0xFF8A2BE2)
val SuccessGreen = Color(0xFF00E676)
val ErrorRed = Color(0xFFFF6B7A)
val TextPrimary = Color(0xFFF0F4FF)
val TextSecondary = Color(0xFF8B9DC3)

private val AutoIajmColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = DeepVoidBlack,
    secondary = ElectricBlue,
    onSecondary = TextPrimary,
    tertiary = CyberViolet,
    background = DeepVoidBlack,
    onBackground = TextPrimary,
    surface = DarkNavySurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassPanelColor,
    onSurfaceVariant = TextSecondary
)

@Composable
fun AutoIajmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AutoIajmColorScheme,
        content = content
    )
}

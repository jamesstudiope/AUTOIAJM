package com.autoiajm.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.autoiajm.app.ui.screens.HomeScreen
import com.autoiajm.app.ui.screens.ModulePlaceholderScreen

@Composable
fun AutoIajmNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(onNavigate = { route -> navController.navigate(route) })
        }
        composable("assistant") { ModulePlaceholderScreen("Asistente IA (Gemini API)") { navController.popBackStack() } }
        composable("vision") { ModulePlaceholderScreen("Visión de Pantalla (MediaProjection)") { navController.popBackStack() } }
        composable("automation") { ModulePlaceholderScreen("Automatización (AccessibilityService)") { navController.popBackStack() } }
        composable("memory") { ModulePlaceholderScreen("Memoria Inteligente (Room DB)") { navController.popBackStack() } }
        composable("voice") { ModulePlaceholderScreen("Conversación por Voz (STT / TTS)") { navController.popBackStack() } }
        composable("settings") { ModulePlaceholderScreen("Configuración y Permisos") { navController.popBackStack() } }
    }
}

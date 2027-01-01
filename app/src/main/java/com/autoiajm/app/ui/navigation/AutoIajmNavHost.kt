package com.autoiajm.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.autoiajm.app.app
import com.autoiajm.app.ui.ChatViewModel
import com.autoiajm.app.ui.screens.AssistantScreen
import com.autoiajm.app.ui.screens.AutomationScreen
import com.autoiajm.app.ui.screens.HomeScreen
import com.autoiajm.app.ui.screens.MemoryScreen
import com.autoiajm.app.ui.screens.SettingsScreen
import com.autoiajm.app.ui.screens.VisionScreen
import com.autoiajm.app.ui.screens.VoiceScreen

object Routes {
    const val HOME = "home"
    const val ASSISTANT = "assistant"
    const val VISION = "vision"
    const val AUTOMATION = "automation"
    const val MEMORY = "memory"
    const val VOICE = "voice"
    const val SETTINGS = "settings"

    val all = setOf(HOME, ASSISTANT, VISION, AUTOMATION, MEMORY, VOICE, SETTINGS)
}

@Composable
fun AutoIajmNavHost() {
    val app = LocalContext.current.app
    val navController = rememberNavController()
    // Se crea aquí, fuera de las rutas, para que todas compartan la misma conversación.
    val chat: ChatViewModel = viewModel()
    val pendingRoute by app.pendingRoute.collectAsState()

    // Siempre queda Inicio debajo, sin acumular pantallas repetidas.
    fun open(route: String) {
        if (navController.currentDestination?.route == route) return
        navController.navigate(route) {
            popUpTo(Routes.HOME)
            launchSingleTop = true
        }
    }
    fun back() {
        navController.popBackStack(Routes.HOME, inclusive = false)
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) { HomeScreen(chat, onNavigate = ::open) }
        composable(Routes.ASSISTANT) {
            AssistantScreen(chat, onBack = ::back, onOpenSettings = { open(Routes.SETTINGS) })
        }
        composable(Routes.VISION) { VisionScreen(onBack = ::back) }
        composable(Routes.AUTOMATION) { AutomationScreen(onBack = ::back) }
        composable(Routes.MEMORY) { MemoryScreen(onBack = ::back) }
        composable(Routes.VOICE) { VoiceScreen(chat, onBack = ::back) }
        composable(Routes.SETTINGS) { SettingsScreen(onBack = ::back) }
    }

    LaunchedEffect(pendingRoute) {
        pendingRoute?.let {
            open(it)
            app.pendingRoute.value = null
        }
    }
}

package com.autoiajm.app.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.autoiajm.app.asistente.AsistenteViewModel
import com.autoiajm.app.asistente.Ejecutor
import com.autoiajm.app.ui.screens.*
import com.autoiajm.app.ui.theme.*

private data class Seccion(val ruta: String, val nombre: String, val icono: ImageVector)

private val secciones = listOf(
    Seccion("home", "Inicio", Icons.Default.Home),
    Seccion("voice", "Voz", Icons.Default.Mic),
    Seccion("automation", "Auto", Icons.Default.Bolt),
    Seccion("vision", "Visión", Icons.Default.Visibility),
    Seccion("memory", "Memoria", Icons.Default.Memory)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoIajmNavHost(asistente: AsistenteViewModel) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val ruta = nav.currentBackStackEntryAsState().value?.destination?.route
    val seccion = secciones.firstOrNull { it.ruta == ruta }

    // Hace lo que pidió la persona, esté en la pantalla que esté.
    LaunchedEffect(asistente) {
        asistente.acciones.collect { accion -> Ejecutor.hacer(context, accion)?.let(asistente::avisar) }
    }
    LaunchedEffect(asistente.escucharAlAbrir, ruta != null) { // Con ruta ya hay pantallas a las que ir.
        if (asistente.escucharAlAbrir && ruta != null) nav.abrirSeccion("voice")
    }

    Scaffold(
        containerColor = DeepVoidBlack,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (ruta) {
                            "settings" -> "Ajustes"
                            "optimize" -> "Optimizar"
                            "home", null -> "AUTOIAJM"
                            else -> seccion?.nombre.orEmpty()
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    if (ruta != null && seccion == null) {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = NeonCyan)
                        }
                    }
                },
                actions = {
                    if (ruta != "settings") {
                        IconButton(onClick = { nav.navigate("settings") { launchSingleTop = true } }) {
                            Icon(Icons.Default.Settings, "Ajustes", tint = NeonCyan)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DeepVoidBlack)
            )
        },
        bottomBar = {
            // Con el teclado abierto estorba: se necesita ese espacio para el chat.
            val teclado = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            if (seccion != null && !teclado) {
                NavigationBar(containerColor = DarkNavySurface) {
                    secciones.forEach {
                        NavigationBarItem(
                            selected = it.ruta == ruta,
                            onClick = { nav.abrirSeccion(it.ruta) },
                            icon = { Icon(it.icono, contentDescription = null) },
                            label = { Text(it.nombre, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = DeepVoidBlack,
                                selectedTextColor = NeonCyan,
                                indicatorColor = NeonCyan,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { bordes ->
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.fillMaxSize().padding(bordes).consumeWindowInsets(bordes).imePadding()
        ) {
            composable("home") { HomeScreen(asistente, abrir = { nav.irA(it) }) }
            composable("voice") { VoiceScreen(asistente) }
            composable("automation") { AutomationScreen(asistente) }
            composable("vision") { VisionScreen(asistente) }
            composable("memory") { MemoryScreen(asistente) }
            composable("optimize") { OptimizeScreen() }
            composable("settings") { SettingsScreen(asistente) }
        }
    }
}

private fun NavHostController.irA(ruta: String) {
    if (secciones.any { it.ruta == ruta }) abrirSeccion(ruta) else navigate(ruta) { launchSingleTop = true }
}

private fun NavHostController.abrirSeccion(ruta: String) = navigate(ruta) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

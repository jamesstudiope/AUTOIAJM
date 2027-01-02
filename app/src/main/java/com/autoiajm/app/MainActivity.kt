package com.autoiajm.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.autoiajm.app.services.VoiceWakeController
import com.autoiajm.app.services.VoiceWakeService
import com.autoiajm.app.speech.Conversation
import com.autoiajm.app.ui.navigation.AutoIajmNavHost
import com.autoiajm.app.ui.navigation.Routes
import com.autoiajm.app.ui.theme.AutoIajmTheme
import com.autoiajm.app.ui.theme.DeepVoidBlack

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La app siempre es oscura: la hora y la batería van en blanco aunque el teléfono use el tema claro.
        enableEdgeToEdge(
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.dark(Color.TRANSPARENT)
        )
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            AutoIajmTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = DeepVoidBlack
                ) {
                    AutoIajmNavHost()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        app.isVisible = true
        // Android no deja encender el micrófono en segundo plano: se retoma al abrir la app.
        if (app.preferences.wakeEnabled && VoiceWakeController.hasMicPermission(this)) {
            VoiceWakeController.start(this)
        }
    }

    override fun onStop() {
        super.onStop()
        app.isVisible = false
        // Sin la palabra clave activa, la app no usa el micrófono cuando no se ve. Si se está cumpliendo
        // una orden en otra app, la charla termina sola al acabar.
        val acting = app.conversation.state.value.step == Conversation.Step.ACTING
        if (!VoiceWakeService.running.value && !acting && !isChangingConfigurations) app.conversation.stop()
    }

    private fun handleIntent(intent: Intent?) {
        val route = intent?.getStringExtra(EXTRA_ROUTE)?.takeIf { it in Routes.all } ?: return
        app.pendingRoute.value = route
    }

    companion object {
        const val EXTRA_ROUTE = "route"
    }
}

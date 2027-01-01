package com.autoiajm.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.autoiajm.app.asistente.AsistenteViewModel
import com.autoiajm.app.ui.navigation.AutoIajmNavHost
import com.autoiajm.app.ui.theme.AutoIajmTheme

class MainActivity : ComponentActivity() {
    private val asistente: AsistenteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La app siempre es oscura: la hora y la batería van en blanco.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        if (savedInstanceState == null) revisarLlamada(intent)
        setContent {
            AutoIajmTheme { AutoIajmNavHost(asistente) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        revisarLlamada(intent)
    }

    /** VoiceWakeService abre la app así cuando oye la palabra clave. */
    private fun revisarLlamada(intent: Intent?) {
        if (intent?.getBooleanExtra("wake_word_triggered", false) == true) asistente.escucharAlAbrir = true
    }
}

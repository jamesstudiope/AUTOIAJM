package com.autoiajm.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.autoiajm.app.ui.navigation.AutoIajmNavHost
import com.autoiajm.app.ui.navigation.Routes
import com.autoiajm.app.ui.theme.AutoIajmTheme
import com.autoiajm.app.ui.theme.DeepVoidBlack

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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

    private fun handleIntent(intent: Intent?) {
        val route = intent?.getStringExtra(EXTRA_ROUTE)?.takeIf { it in Routes.all } ?: return
        if (intent.getBooleanExtra(EXTRA_WAKE_WORD, false)) app.wakeRequested.value = true
        app.pendingRoute.value = route
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        const val EXTRA_WAKE_WORD = "wake_word_triggered"
    }
}

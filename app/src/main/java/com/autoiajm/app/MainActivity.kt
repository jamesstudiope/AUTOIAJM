package com.autoiajm.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.autoiajm.app.ui.navigation.AutoIajmNavHost
import com.autoiajm.app.ui.theme.AutoIajmTheme
import com.autoiajm.app.ui.theme.DeepVoidBlack

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
}

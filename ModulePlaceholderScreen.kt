package com.autoiajm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.autoiajm.app.ui.theme.DeepVoidBlack
import com.autoiajm.app.ui.theme.NeonCyan
import com.autoiajm.app.ui.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModulePlaceholderScreen(title: String, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = NeonCyan)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DeepVoidBlack)
            )
        },
        containerColor = DeepVoidBlack
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(DeepVoidBlack),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Módulo conectado: $title\nConfigura los permisos y la clave de Gemini API en Ajustes.",
                color = TextPrimary,
                modifier = Modifier.padding(24.dp)
            )
        }
    }
}

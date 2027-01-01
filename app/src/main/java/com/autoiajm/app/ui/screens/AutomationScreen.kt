package com.autoiajm.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.autoiajm.app.app
import com.autoiajm.app.automation.AutomationPlanner
import com.autoiajm.app.automation.AutomationStep
import com.autoiajm.app.data.remote.GeminiException
import com.autoiajm.app.services.AutoIajmAccessibilityService
import com.autoiajm.app.ui.components.ErrorText
import com.autoiajm.app.ui.components.ModuleScaffold
import com.autoiajm.app.ui.components.Panel
import com.autoiajm.app.ui.theme.SuccessGreen
import com.autoiajm.app.ui.theme.TextPrimary
import com.autoiajm.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun AutomationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val planner = remember { AutomationPlanner(app.gemini) }
    val service by AutoIajmAccessibilityService.instance.collectAsState()
    val run by app.automation.state.collectAsState()

    var order by rememberSaveable { mutableStateOf("") }
    var steps by remember { mutableStateOf<List<AutomationStep>>(emptyList()) }
    var planning by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModuleScaffold("Automatización", onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (service == null) {
                Panel {
                    Text("Activa el servicio de accesibilidad", color = TextPrimary)
                    Text(
                        "AUTOIAJM lo necesita para tocar y escribir en otras apps. " +
                            "Si Android lo muestra como «Ajuste restringido», ve a Ajustes → " +
                            "Información de la app → menú ⋮ → Permitir ajustes restringidos.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }) { Text("Abrir Accesibilidad") }
                }
            }

            Panel {
                OutlinedTextField(
                    value = order,
                    onValueChange = { order = it },
                    label = { Text("¿Qué tarea hago?") },
                    supportingText = { Text("Indica la app y lo que hay que hacer en ella.") },
                    enabled = !planning && !run.running,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = order.isNotBlank() && !planning && !run.running,
                    onClick = {
                        planning = true
                        error = null
                        steps = emptyList()
                        app.automation.reset()
                        scope.launch {
                            try {
                                steps = planner.plan(order.trim())
                            } catch (e: GeminiException) {
                                error = e.message
                            } finally {
                                planning = false
                            }
                        }
                    }
                ) { Text(if (planning) "Preparando…" else "Preparar pasos") }
                error?.let { ErrorText(it) }
            }

            if (steps.isNotEmpty()) {
                Panel {
                    Text("Revisa los pasos antes de ejecutarlos", color = TextPrimary)
                    steps.forEachIndexed { index, step ->
                        Text(
                            "${index + 1}. ${step.describe()}",
                            color = if (index < run.completed) SuccessGreen else TextSecondary
                        )
                    }
                    if (run.running) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        OutlinedButton(onClick = app.automation::stop) { Text("Detener") }
                    } else {
                        Button(enabled = service != null, onClick = { app.automation.run(steps) }) {
                            Text("Ejecutar")
                        }
                    }
                }
            }
            run.message?.let {
                if (run.failed) ErrorText(it) else Text(it, color = SuccessGreen)
            }
        }
    }
}

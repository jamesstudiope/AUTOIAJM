package com.autoiajm.app.ui.screens

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.autoiajm.app.ui.theme.*

private data class Medida(val nombre: String, val detalle: String, val parte: Float)

@Composable
fun OptimizeScreen() {
    val context = LocalContext.current
    var medidas by remember { mutableStateOf(emptyList<Medida>()) }
    LifecycleResumeEffect(Unit) { // Al volver de liberar espacio, los números se actualizan.
        medidas = medir(context)
        onPauseOrDispose { }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        medidas.forEach {
            Tarjeta(Modifier.fillMaxWidth()) {
                Titulo(it.nombre)
                Detalle(it.detalle)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator({ it.parte }, Modifier.fillMaxWidth(), NeonCyan, GlassPanelColor)
            }
        }
        Detalle("Android no deja que una app limpie a las demás. Estos botones te llevan al lugar donde puedes hacerlo tú.")
        Acceso("Liberar espacio", StorageManager.ACTION_MANAGE_STORAGE)
        Acceso("Ver qué gasta batería", Intent.ACTION_POWER_USAGE_SUMMARY)
        Acceso("Cerrar o quitar apps", Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)
    }
}

@Composable
private fun Acceso(nombre: String, destino: String) {
    val context = LocalContext.current
    OutlinedButton(
        onClick = {
            try {
                context.startActivity(Intent(destino))
            } catch (_: ActivityNotFoundException) {
                context.startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text(nombre) }
}

private fun medir(context: Context): List<Medida> {
    fun peso(bytes: Long) = Formatter.formatShortFileSize(context, bytes)

    val bateria = context.getSystemService(BatteryManager::class.java)
        .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    val memoria = ActivityManager.MemoryInfo()
        .also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
    val disco = StatFs(Environment.getDataDirectory().path)
    return listOf(
        Medida("Batería", "Queda $bateria %", bateria / 100f),
        Medida(
            "Memoria RAM",
            "Libre: ${peso(memoria.availMem)} de ${peso(memoria.totalMem)}",
            1f - memoria.availMem.toFloat() / memoria.totalMem
        ),
        Medida(
            "Espacio",
            "Libre: ${peso(disco.availableBytes)} de ${peso(disco.totalBytes)}",
            1f - disco.availableBytes.toFloat() / disco.totalBytes
        )
    )
}

package com.autoiajm.app.services

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object VoiceWakeController {
    fun hasRequiredPermissions(context: Context): Boolean {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return hasMic && hasNotif
    }

    fun start(context: Context) {
        val intent = Intent(context, VoiceWakeService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            context.startService(intent)
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, VoiceWakeService::class.java))
    }

    /** Devuelve si empezó a escuchar. */
    fun encender(context: Context): Boolean = try {
        start(context)
        true
    } catch (_: RuntimeException) { // Android puede negarlo, por ejemplo si la app ya no está delante.
        false
    }

    /** Suelta el micrófono para que lo use el chat. */
    fun pausar(context: Context) = avisar(context, VoiceWakeService.ACTION_PAUSE_MIC)

    fun reanudar(context: Context) = avisar(context, VoiceWakeService.ACTION_RESUME_MIC)

    private fun avisar(context: Context, orden: String) {
        if (!VoiceWakeService.activo) return
        try {
            context.startService(Intent(context, VoiceWakeService::class.java).setAction(orden))
        } catch (_: IllegalStateException) {
            // La app ya no está delante: el servicio sigue como estaba.
        }
    }
}

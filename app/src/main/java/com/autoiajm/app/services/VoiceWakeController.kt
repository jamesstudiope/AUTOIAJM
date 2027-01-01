package com.autoiajm.app.services

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

object VoiceWakeController {
    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /** Solo puede llamarse con la app en primer plano y el permiso de micrófono concedido. */
    fun start(context: Context): Boolean = try {
        ContextCompat.startForegroundService(context, Intent(context, VoiceWakeService::class.java))
        true
    } catch (_: IllegalStateException) {
        false
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, VoiceWakeService::class.java))
    }
}

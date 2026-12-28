package com.autoiajm.app.services

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

object VoiceWakeController {
    const val REQ_MIC_AND_NOTIF = 4042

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

    fun requestPermissions(activity: Activity) {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        ActivityCompat.requestPermissions(activity, perms.toTypedArray(), REQ_MIC_AND_NOTIF)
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

    fun onToggleWakeWord(activity: Activity, enable: Boolean, onStateChange: (Boolean) -> Unit) {
        if (!enable) {
            stop(activity)
            onStateChange(false)
            return
        }

        if (!hasRequiredPermissions(activity)) {
            requestPermissions(activity)
            onStateChange(false)
            return
        }

        try {
            start(activity)
            onStateChange(true)
        } catch (_: Exception) {
            onStateChange(false)
        }
    }
}

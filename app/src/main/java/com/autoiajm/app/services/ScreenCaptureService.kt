package com.autoiajm.app.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.autoiajm.app.MainActivity
import com.autoiajm.app.R
import com.autoiajm.app.ui.navigation.Routes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Hace una única captura de pantalla, con el permiso que el usuario acaba de conceder. */
class ScreenCaptureService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var projection: MediaProjection? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val data = intent?.let { IntentCompat.getParcelableExtra(it, EXTRA_DATA, Intent::class.java) }
        if (data == null || projection != null) {
            if (data == null) stopSelf()
            return START_NOT_STICKY
        }
        createChannel()
        startForeground(
            NOTIFICATION_ID,
            notification("La pantalla se capturará en $DELAY_SECONDS segundos").setOngoing(true).build(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        )
        scope.launch {
            try {
                val manager = getSystemService(MediaProjectionManager::class.java)
                val active = manager.getMediaProjection(intent.getIntExtra(EXTRA_RESULT_CODE, 0), data)
                    ?: error("sin permiso de captura")
                projection = active
                active.registerCallback(object : MediaProjection.Callback() {
                    override fun onStop() = stopSelf()
                }, Handler(Looper.getMainLooper()))
                delay(DELAY_SECONDS * 1000L)
                result.value = Result(bitmap = capture(active))
                returnToApp("Captura lista")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                result.value = Result(error = "No se pudo capturar la pantalla.")
                returnToApp("No se pudo capturar la pantalla")
            } finally {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun capture(projection: MediaProjection): Bitmap {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        val reader = ImageReader.newInstance(metrics.widthPixels, metrics.heightPixels, PixelFormat.RGBA_8888, 2)
        val display = projection.createVirtualDisplay(
            "autoiajm_capture",
            metrics.widthPixels, metrics.heightPixels, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface, null, null
        )
        try {
            repeat(20) {
                delay(250)
                reader.acquireLatestImage()?.use { image ->
                    return withContext(Dispatchers.Default) { image.toBitmap() }
                }
            }
            error("no se recibió ninguna imagen")
        } finally {
            display?.release()
            reader.close()
        }
    }

    private fun Image.toBitmap(): Bitmap {
        val plane = planes[0]
        // Cada fila puede traer relleno al final, que hay que recortar.
        val rowWidth = plane.rowStride / plane.pixelStride
        val padded = Bitmap.createBitmap(rowWidth, height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(plane.buffer)
        val full = Bitmap.createBitmap(padded, 0, 0, width, height)
        val scale = MAX_SIDE.toFloat() / maxOf(width, height)
        return if (scale >= 1f) full
        else Bitmap.createScaledBitmap(full, (width * scale).toInt(), (height * scale).toInt(), true)
    }

    private fun returnToApp(message: String) {
        // Sin permiso de superposición, Android no deja abrir la app desde segundo plano.
        if (Settings.canDrawOverlays(this)) {
            startActivity(openVisionIntent())
        } else {
            getSystemService(NotificationManager::class.java).notify(
                RESULT_NOTIFICATION_ID,
                notification("$message. Toca para verla.").setAutoCancel(true).build()
            )
        }
    }

    private fun openVisionIntent() = Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .putExtra(MainActivity.EXTRA_ROUTE, Routes.VISION)

    private fun notification(text: String): NotificationCompat.Builder =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Visión de pantalla")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, REQUEST_OPEN, openVisionIntent(),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )

    private fun createChannel() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Captura de pantalla", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    override fun onDestroy() {
        scope.cancel()
        projection?.stop()
        projection = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    class Result(val bitmap: Bitmap? = null, val error: String? = null)

    companion object {
        const val DELAY_SECONDS = 4
        private const val CHANNEL_ID = "autoiajm_capture"
        private const val NOTIFICATION_ID = 4051
        private const val RESULT_NOTIFICATION_ID = 4052
        private const val REQUEST_OPEN = 2
        private const val MAX_SIDE = 1600
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_DATA = "data"

        /** Última captura; solo se guarda en memoria. */
        val result = MutableStateFlow<Result?>(null)

        fun start(context: Context, resultCode: Int, data: Intent) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ScreenCaptureService::class.java)
                    .putExtra(EXTRA_RESULT_CODE, resultCode)
                    .putExtra(EXTRA_DATA, data)
            )
        }
    }
}

package com.autoiajm.app.asistente

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import java.text.Normalizer
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** Hace en el celular lo que dice una [Accion]. Nada se envía sin que la persona lo confirme. */
object Ejecutor {

    /** Devuelve null si salió bien, o qué decirle a la persona si no se pudo. */
    fun hacer(context: Context, accion: Accion): String? {
        val intent = when (accion) {
            is Accion.Alarma -> Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, accion.hora)
                .putExtra(AlarmClock.EXTRA_MINUTES, accion.minuto)
                .putExtra(AlarmClock.EXTRA_MESSAGE, accion.texto)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false) // Así se ve que la alarma quedó puesta.
            is Accion.Temporizador -> Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, accion.segundos)
                .putExtra(AlarmClock.EXTRA_MESSAGE, accion.texto)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            is Accion.AbrirApp -> buscarApp(context, accion.nombre)
                ?: return "No encontré la app «${accion.nombre}» en tu celular."
            is Accion.Buscar -> ver("https://www.google.com/search?q=${Uri.encode(accion.texto)}")
            is Accion.Mapa -> ver("https://www.google.com/maps/search/?api=1&query=${Uri.encode(accion.lugar)}")
            is Accion.Llamar -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", accion.numero, null))
            is Accion.WhatsApp -> ver("https://wa.me/${accion.numero}?text=${Uri.encode(accion.texto)}")
            is Accion.Correo -> Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                .putExtra(Intent.EXTRA_EMAIL, arrayOf(accion.para))
                .putExtra(Intent.EXTRA_SUBJECT, accion.asunto)
                .putExtra(Intent.EXTRA_TEXT, accion.texto)
            is Accion.Evento -> evento(accion)
            is Accion.Recordar -> return null // Lo guarda AsistenteViewModel.
        }
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            null
        } catch (_: ActivityNotFoundException) {
            "Tu celular no tiene una app para hacer eso."
        } catch (_: SecurityException) {
            "Tu celular no me dejó hacer eso."
        }
    }

    private fun ver(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))

    private fun evento(accion: Accion.Evento): Intent {
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, accion.titulo)
        try {
            val inicio = LocalDateTime.parse(accion.inicio).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, inicio)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, inicio + 3_600_000)
        } catch (_: DateTimeParseException) {
            // Sin fecha clara, el calendario abre y la persona la elige.
        }
        return intent
    }

    private fun buscarApp(context: Context, nombre: String): Intent? {
        val pedido = simple(nombre)
        val gestor = context.packageManager
        val apps = gestor.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { simple(it.loadLabel(gestor).toString()) to it.activityInfo.packageName }
        val paquete = (apps.firstOrNull { it.first == pedido }
            ?: apps.filter { it.first.startsWith(pedido) }.minByOrNull { it.first.length }
            ?: apps.filter { pedido.length > 2 && pedido in it.first }.minByOrNull { it.first.length })?.second
        return paquete?.let { gestor.getLaunchIntentForPackage(it) }
    }

    private fun simple(texto: String) = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
        .filter { it.isLetterOrDigit() }
}

package com.autoiajm.app.assistant

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.provider.Telephony
import com.autoiajm.app.automation.AutomationRunner
import com.autoiajm.app.automation.AutomationStep
import com.autoiajm.app.automation.findApp
import com.autoiajm.app.services.AutoIajmAccessibilityService
import kotlinx.coroutines.flow.first

/** Hace en el teléfono lo que dice una [Action]. */
class PhoneActions(
    private val context: Context,
    private val runner: AutomationRunner,
    private val isAppVisible: () -> Boolean
) {
    val contacts = Contacts(context)

    /** La app puede pulsar botones en otras apps. */
    val canTouchScreen get() = AutoIajmAccessibilityService.instance.value != null

    fun hasWhatsApp() = whatsAppPackage() != null

    fun perform(action: Action): Outcome = when (action) {
        is Action.SetAlarm -> open(
            Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, action.hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
            done = "Alarma puesta a las %d:%02d.".format(action.hour, action.minute), stays = true
        )
        is Action.SetTimer -> open(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
                .putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
            done = "Temporizador en marcha.", stays = true
        )
        is Action.OpenApp -> findApp(context, action.name)?.let { open(it) }
            ?: Outcome("No encuentro la app ${action.name} en tu teléfono.", leaves = false)
        is Action.Search -> open(view("https://www.google.com/search?q=${Uri.encode(action.text)}"))
        is Action.ShowMap ->
            open(view("https://www.google.com/maps/search/?api=1&query=${Uri.encode(action.place)}"))
        is Action.Call, is Action.Message, is Action.Remember, is Action.Task -> error("Lo atiende Assistant")
    }

    /** Deja el número marcado; la llamada la empieza el usuario. */
    fun dial(contact: Contact): Outcome =
        open(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", contact.number, null)))

    suspend fun send(contact: Contact, text: String, sms: Boolean): Outcome {
        val app = if (sms) Telephony.Sms.getDefaultSmsPackage(context) else whatsAppPackage()
        val intent = if (sms) {
            Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", contact.number, null)).putExtra("sms_body", text)
        } else {
            view("https://wa.me/${contact.number.removePrefix("+")}?text=${Uri.encode(text)}")
        }
        val opened = open(intent.setPackage(app))
        val service = AutoIajmAccessibilityService.instance.value
        return when {
            !opened.leaves -> opened
            service == null || app == null -> Outcome("Toca Enviar para mandarlo.", leaves = true)
            service.pressSend(app, text) -> Outcome("Mensaje enviado a ${contact.name}.", leaves = true)
            else -> Outcome("No he podido confirmar el envío. Revísalo en la pantalla.", leaves = true)
        }
    }

    suspend fun run(steps: List<AutomationStep>): Outcome {
        locked()?.let { return it }
        runner.run(steps)
        return Outcome(runner.state.first { !it.running }.message.orEmpty(), leaves = true)
    }

    private fun locked(): Outcome? =
        if (context.getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            Outcome("El teléfono está bloqueado. Desbloquéalo y pídemelo otra vez.", leaves = false)
        } else {
            null
        }

    /** [stays]: no muestra otra app, así que también sirve con el teléfono bloqueado. */
    private fun open(intent: Intent, done: String = "", stays: Boolean = false): Outcome {
        if (!stays) locked()?.let { return it }
        // Android solo deja abrir pantallas desde segundo plano con uno de estos permisos.
        val service = AutoIajmAccessibilityService.instance.value
        if (service == null && !isAppVisible() && !Settings.canDrawOverlays(context)) {
            return Outcome(
                "Para hacerlo fuera de AUTOIAJM necesito un permiso: activa Superposición en la sección Voz.",
                leaves = false
            )
        }
        return try {
            (service ?: context).startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Outcome(done, leaves = !stays)
        } catch (_: ActivityNotFoundException) {
            Outcome("Tu teléfono no tiene una app para hacer eso.", leaves = false)
        } catch (_: SecurityException) {
            Outcome("Tu teléfono no me ha dejado hacer eso.", leaves = false)
        }
    }

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))

    private fun whatsAppPackage(): String? = listOf("com.whatsapp", "com.whatsapp.w4b")
        .firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }
}

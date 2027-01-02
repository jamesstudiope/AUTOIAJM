package com.autoiajm.app.assistant

import com.autoiajm.app.automation.AutomationPlanner
import com.autoiajm.app.data.ChatRepository
import com.autoiajm.app.data.local.MemoryDao
import com.autoiajm.app.data.local.MemoryEntity
import com.autoiajm.app.speech.isNo
import com.autoiajm.app.speech.isYes

/** [leaves]: lo que se ha hecho está en otra app, así que la charla termina ahí. */
data class Outcome(val text: String, val leaves: Boolean)

/** [perform] hace lo que se ha pedido. Se ejecuta después de decir [text]. */
class Answer(val text: String, val perform: (suspend () -> Outcome)? = null)

/** Contesta y cumple órdenes, por voz o por escrito. Lo que no se puede deshacer se confirma antes. */
class Assistant(
    private val chat: ChatRepository,
    private val memories: MemoryDao,
    private val planner: AutomationPlanner,
    private val phone: PhoneActions
) {
    private var pending: (suspend () -> Outcome)? = null

    fun cancelPending() {
        pending = null
    }

    /** [text] es null para volver a intentar contestar al último mensaje. */
    suspend fun ask(text: String?, spoken: Boolean = false): Answer {
        text?.let { chat.addUserMessage(it) }
        val confirmed = pending
        pending = null
        if (confirmed != null && text != null) {
            if (isYes(text)) return answer("Voy.", confirmed)
            if (isNo(text)) return answer("De acuerdo, no lo hago.")
        }

        val reply = chat.reply(spoken)
        return when (val action = reply.action) {
            null -> answer(reply.text)
            is Action.Remember -> {
                memories.insertMemory(MemoryEntity(title = action.title, content = action.text))
                answer(reply.text)
            }
            is Action.Message -> message(action)
            is Action.Call -> when (val match = phone.contacts.find(action.contact)) {
                is ContactMatch.Unclear -> answer(match.message)
                is ContactMatch.Found -> answer(reply.text) { phone.dial(match.contact) }
            }
            is Action.Task -> task(action)
            else -> answer(reply.text) { phone.perform(action) }
        }
    }

    private suspend fun message(action: Action.Message): Answer {
        val contact = when (val match = phone.contacts.find(action.contact)) {
            is ContactMatch.Unclear -> return answer(match.message)
            is ContactMatch.Found -> match.contact
        }
        val sms = action.sms || !phone.hasWhatsApp()
        val app = if (sms) "SMS" else "WhatsApp"
        val send: suspend () -> Outcome = { phone.send(contact, action.text, sms) }
        // Sin accesibilidad, el último toque lo da el usuario: no hace falta preguntar antes.
        if (!phone.canTouchScreen) return answer("Te dejo listo el mensaje para ${contact.name} por $app.", send)
        pending = send
        return answer("Mensaje por $app para ${contact.name}: «${action.text}». ¿Lo envío?")
    }

    private suspend fun task(action: Action.Task): Answer {
        if (!phone.canTouchScreen) {
            return answer("Para hacer eso tengo que tocar la pantalla por ti. Activa Accesibilidad en la sección Voz de AUTOIAJM.")
        }
        val steps = planner.plan(action.order)
        pending = { phone.run(steps) }
        return answer("Haría esto: ${steps.joinToString("; ") { it.describe() }}. ¿Lo hago?")
    }

    private suspend fun answer(text: String, perform: (suspend () -> Outcome)? = null): Answer {
        chat.addReply(text)
        if (perform == null) return Answer(text)
        return Answer(text) { perform().also { if (it.text.isNotEmpty()) chat.addReply(it.text) } }
    }
}

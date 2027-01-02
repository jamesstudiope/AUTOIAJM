package com.autoiajm.app

import android.app.Application
import android.content.Context
import com.autoiajm.app.assistant.Assistant
import com.autoiajm.app.assistant.PhoneActions
import com.autoiajm.app.automation.AutomationPlanner
import com.autoiajm.app.automation.AutomationRunner
import com.autoiajm.app.data.ChatRepository
import com.autoiajm.app.data.local.AppPreferences
import com.autoiajm.app.data.local.AutoIajmDatabase
import com.autoiajm.app.data.remote.GeminiClient
import com.autoiajm.app.speech.Conversation
import com.autoiajm.app.speech.SpeechController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/** Mantiene las dependencias compartidas por pantallas y servicios. */
class AutoIajmApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val preferences by lazy { AppPreferences(this) }
    val database by lazy { AutoIajmDatabase.create(this) }
    val gemini by lazy { GeminiClient(preferences) }
    val chat by lazy { ChatRepository(database.chatDao(), database.memoryDao(), gemini) }
    val speech by lazy { SpeechController(this) }
    val conversation by lazy { Conversation(scope, speech, assistant) }
    val automation by lazy { AutomationRunner(scope) }
    val assistant by lazy {
        Assistant(
            chat, database.memoryDao(), AutomationPlanner(gemini),
            PhoneActions(this, automation, isAppVisible = { isVisible })
        )
    }

    /** La pantalla de la app está a la vista. */
    var isVisible = false

    /** Ruta que un servicio o una notificación ha pedido abrir. */
    val pendingRoute = MutableStateFlow<String?>(null)

    /** Se ha tocado el robot: la pantalla de voz debe empezar a conversar. */
    val talkRequested = MutableStateFlow(false)
}

val Context.app: AutoIajmApp get() = applicationContext as AutoIajmApp

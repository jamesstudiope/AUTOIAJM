package com.autoiajm.app.assistant

import com.google.gson.Gson
import com.google.gson.JsonParseException

/** Algo que el usuario ha pedido hacer en el teléfono. */
sealed interface Action {
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : Action
    data class SetTimer(val seconds: Int, val label: String) : Action
    data class OpenApp(val name: String) : Action
    data class Search(val text: String) : Action
    data class ShowMap(val place: String) : Action
    /** [contact] es un nombre de la agenda o un número. */
    data class Call(val contact: String) : Action
    data class Message(val contact: String, val text: String, val sms: Boolean) : Action
    data class Remember(val title: String, val text: String) : Action
    /** Varios pasos dentro de otra app. */
    data class Task(val order: String) : Action
}

data class Reply(val text: String, val action: Action? = null) {
    companion object {
        private class Raw(val respuesta: String?, val accion: RawAction?)
        private class RawAction(
            val tipo: String?, val nombre: String?, val texto: String?,
            val hora: Int?, val minuto: Int?, val segundos: Int?
        )

        /** Si Gemini contesta con texto suelto, se muestra tal cual, sin ninguna acción. */
        fun parse(answer: String): Reply {
            val raw = try {
                Gson().fromJson(answer, Raw::class.java)
            } catch (_: JsonParseException) {
                null
            }
            val action = raw?.accion?.toAction()
            val text = raw?.respuesta.orEmpty().trim()
            return when {
                raw == null -> Reply(answer.trim())
                text.isNotEmpty() -> Reply(text, action)
                action != null -> Reply("Voy.", action)
                else -> Reply("No he entendido qué necesitas. ¿Me lo dices de otra forma?")
            }
        }

        private fun RawAction.toAction(): Action? {
            val name = nombre.orEmpty().trim()
            val text = texto.orEmpty().trim()
            return when (tipo) {
                "alarma" -> Action.SetAlarm(hora ?: -1, minuto ?: 0, text)
                    .takeIf { it.hour in 0..23 && it.minute in 0..59 }
                "temporizador" -> Action.SetTimer(segundos ?: 0, text).takeIf { it.seconds in 1..86_400 }
                "abrir_app" -> Action.OpenApp(name).takeIf { name.isNotEmpty() }
                "buscar" -> Action.Search(text).takeIf { text.isNotEmpty() }
                "mapa" -> Action.ShowMap(text).takeIf { text.isNotEmpty() }
                "llamar" -> Action.Call(name).takeIf { name.isNotEmpty() }
                "whatsapp", "sms" -> Action.Message(name, text, sms = tipo == "sms")
                    .takeIf { name.isNotEmpty() && text.isNotEmpty() }
                "recordar" -> Action.Remember(name.ifEmpty { text.take(40) }, text).takeIf { text.isNotEmpty() }
                "tarea" -> Action.Task(text).takeIf { text.isNotEmpty() }
                else -> null
            }
        }

        val PROMPT = """
            Contesta con un objeto JSON: «respuesta» es lo que dices y «accion», lo que hay que hacer en el teléfono.
            Omite «accion» si solo estáis conversando. Acciones, con sus campos:
            - alarma: hora (0 a 23), minuto y texto. Suena la próxima vez que llegue esa hora.
            - temporizador: segundos y texto.
            - abrir_app: nombre de la app. Solo para abrirla, sin hacer nada dentro.
            - buscar: texto que se busca en internet.
            - mapa: texto con el lugar o la dirección.
            - llamar: nombre del contacto o número.
            - whatsapp: nombre del contacto o número, y texto del mensaje. Es la opción normal para enviar un mensaje.
            - sms: igual, solo si pide un SMS o mensaje de texto.
            - recordar: nombre (título corto) y texto. Solo si pide recordar o guardar un dato.
            - tarea: texto con la orden completa, si hay que hacer algo dentro de otra app que no esté en esta lista.
            En los mensajes, escribe el texto como lo escribiría el usuario: «dile a mi mamá que ya llego» es
            nombre «mi mamá» y texto «Ya llego». No añadas nada que no haya pedido.
            Si falta un dato, como la hora, a quién o qué decirle, pregúntalo y omite «accion».
            Nunca digas que algo ya está hecho o enviado: la app lo hace después y avisa del resultado.
            No hagas pagos, compras ni transferencias.
        """.trimIndent()

        val SCHEMA: Map<String, Any> = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "respuesta" to mapOf("type" to "string"),
                "accion" to mapOf(
                    "type" to "object",
                    "properties" to mapOf(
                        "tipo" to mapOf(
                            "type" to "string",
                            "enum" to listOf(
                                "alarma", "temporizador", "abrir_app", "buscar", "mapa", "llamar",
                                "whatsapp", "sms", "recordar", "tarea"
                            )
                        ),
                        "nombre" to mapOf("type" to "string"),
                        "texto" to mapOf("type" to "string"),
                        "hora" to mapOf("type" to "integer"),
                        "minuto" to mapOf("type" to "integer"),
                        "segundos" to mapOf("type" to "integer")
                    ),
                    "required" to listOf("tipo")
                )
            ),
            "required" to listOf("respuesta")
        )
    }
}

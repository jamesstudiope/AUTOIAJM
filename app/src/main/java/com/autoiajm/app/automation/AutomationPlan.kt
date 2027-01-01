package com.autoiajm.app.automation

import com.autoiajm.app.data.remote.Content
import com.autoiajm.app.data.remote.GeminiClient
import com.autoiajm.app.data.remote.GeminiException
import com.autoiajm.app.data.remote.Part
import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.text.Normalizer

enum class StepAction(val id: String) {
    OPEN_APP("open_app"),
    TAP("tap"),
    TYPE("type"),
    ENTER("enter"),
    SCROLL_DOWN("scroll_down"),
    SCROLL_UP("scroll_up"),
    BACK("back"),
    HOME("home"),
    NOTIFICATIONS("notifications"),
    WAIT("wait")
}

data class AutomationStep(
    val action: StepAction,
    val target: String = "",
    val text: String = "",
    val seconds: Int = 1
) {
    fun describe(): String = when (action) {
        StepAction.OPEN_APP -> "Abrir la app «$target»"
        StepAction.TAP -> "Tocar «$target»"
        StepAction.TYPE -> "Escribir «$text»" + if (target.isBlank()) "" else " en «$target»"
        StepAction.ENTER -> "Pulsar Intro / Buscar"
        StepAction.SCROLL_DOWN -> "Desplazar hacia abajo"
        StepAction.SCROLL_UP -> "Desplazar hacia arriba"
        StepAction.BACK -> "Volver atrás"
        StepAction.HOME -> "Ir a la pantalla de inicio"
        StepAction.NOTIFICATIONS -> "Abrir las notificaciones"
        StepAction.WAIT -> "Esperar $seconds s"
    }
}

/** Convierte una orden en lenguaje natural en una lista de pasos que el usuario revisa. */
class AutomationPlanner(private val gemini: GeminiClient) {

    suspend fun plan(order: String): List<AutomationStep> =
        parse(gemini.generate(listOf(Content(listOf(Part(text = order)), "user")), PROMPT, SCHEMA))

    companion object {
        const val MAX_STEPS = 20
        private const val MAX_WAIT_SECONDS = 10

        private class RawPlan(val steps: List<RawStep?>?, val problem: String?)
        private class RawStep(val action: String?, val target: String?, val text: String?, val seconds: Int?)

        fun parse(json: String): List<AutomationStep> {
            val raw = try {
                Gson().fromJson(json, RawPlan::class.java)
            } catch (e: JsonParseException) {
                null
            } ?: throw GeminiException("No se pudo interpretar el plan. Prueba a expresar la orden de otra forma.")

            val steps = raw.steps.orEmpty().filterNotNull()
            if (steps.isEmpty()) {
                throw GeminiException(raw.problem?.takeIf { it.isNotBlank() } ?: "No hay pasos posibles para esa orden.")
            }
            if (steps.size > MAX_STEPS) {
                throw GeminiException("La tarea necesita demasiados pasos. Divídela en tareas más cortas.")
            }
            return steps.map { it.toStep() }
        }

        private fun RawStep.toStep(): AutomationStep {
            val kind = StepAction.entries.firstOrNull { it.id == action }
                ?: throw GeminiException("El plan contiene una acción desconocida: $action")
            val cleanTarget = target.orEmpty().trim()
            val cleanText = text.orEmpty()
            val incomplete = when (kind) {
                StepAction.OPEN_APP, StepAction.TAP -> cleanTarget.isEmpty()
                StepAction.TYPE -> cleanText.isEmpty()
                else -> false
            }
            if (incomplete) throw GeminiException("El plan quedó incompleto. Da más detalles en la orden.")
            return AutomationStep(kind, cleanTarget, cleanText, (seconds ?: 1).coerceIn(1, MAX_WAIT_SECONDS))
        }

        private val PROMPT = """
            Conviertes órdenes del usuario en pasos para manejar un teléfono Android mediante accesibilidad.
            Acciones:
            - open_app: abre una app. target = nombre visible de la app.
            - tap: toca un elemento. target = texto visible o descripción exacta y corta del elemento, en el idioma del usuario.
            - type: escribe text en un campo. target = etiqueta del campo, o vacío para el campo activo.
            - enter: pulsa Intro o Buscar en el teclado.
            - scroll_down, scroll_up, back, home, notifications: sin parámetros.
            - wait: espera seconds segundos (1 a 10).
            Usa como máximo $MAX_STEPS pasos y los mínimos necesarios.
            No inventes datos que el usuario no ha dado.
            No incluyas pagos, compras, transferencias, contraseñas ni borrado de datos: en esos casos,
            o si la orden no es posible o no está clara, deja steps vacío y explica el motivo en problem.
        """.trimIndent()

        private val SCHEMA: Map<String, Any> = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "steps" to mapOf(
                    "type" to "array",
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "action" to mapOf("type" to "string", "enum" to StepAction.entries.map { it.id }),
                            "target" to mapOf("type" to "string"),
                            "text" to mapOf("type" to "string"),
                            "seconds" to mapOf("type" to "integer")
                        ),
                        "required" to listOf("action")
                    )
                ),
                "problem" to mapOf("type" to "string")
            ),
            "required" to listOf("steps")
        )
    }
}

private val DIACRITICS = "\\p{InCombiningDiacriticalMarks}+".toRegex()
private val SPACES = "\\s+".toRegex()

/** Minúsculas, sin acentos y con espacios simples, para comparar textos. */
fun normalizeText(input: CharSequence?): String =
    Normalizer.normalize(input?.toString().orEmpty().lowercase(), Normalizer.Form.NFD)
        .replace(DIACRITICS, "")
        .replace(SPACES, " ")
        .trim()

/** 0 = no coincide; cuanto mayor, mejor coincidencia. */
fun matchScore(candidate: CharSequence?, target: String): Int {
    val a = normalizeText(candidate)
    val b = normalizeText(target)
    return when {
        a.isEmpty() || b.isEmpty() -> 0
        a == b -> 3
        a.startsWith(b) -> 2
        a.contains(b) -> 1
        else -> 0
    }
}

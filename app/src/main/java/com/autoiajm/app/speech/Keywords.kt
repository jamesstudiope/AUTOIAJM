package com.autoiajm.app.speech

import com.autoiajm.app.automation.normalizeText

private val GREETINGS = setOf("oye", "hey", "ey", "hola", "ok", "okay")

/** «James» tal como puede escribirlo el reconocedor de voz en español. */
private val NAMES = setOf(
    "james", "jeims", "yeims", "jeyms", "jeimes", "jems", "yems", "jams", "yames", "llames", "auto"
)

private val FAREWELLS = setOf(
    "adios", "chau", "chao", "hasta luego", "hasta manana", "nos vemos", "eso es todo", "nada mas",
    "para", "detente", "termina", "terminar", "callate", "silencio"
)
private val FAREWELL_FILLERS = setOf("ya", "bueno", "ok", "gracias", "muchas", "amigo", "robot") + NAMES

private val REPEATS = setOf("repite", "repitelo", "repiteme", "otra vez", "que dijiste", "como dijiste")

private val YES = setOf(
    "si", "claro", "dale", "ok", "okay", "hazlo", "correcto", "confirmo", "adelante", "acuerdo",
    "envialo", "enviaselo", "mandalo", "mandaselo"
)
private val YES_FILLERS = setOf("por", "favor", "de", "ya", "esta", "bien", "supuesto", "james")
private val NO = setOf("no", "cancela", "cancelar", "cancelalo", "olvidalo", "dejalo", "mejor", "gracias", "lo", "envies", "mandes", "hagas")

private val NOT_WORD = "[^\\p{L}\\p{N}]".toRegex()
private val NOT_SPOKEN = "[*#_`~|]|[\\p{So}\\uFE0F\\u200D]".toRegex()
private val SPACES = "\\s+".toRegex()

private fun cleanWord(word: String) = normalizeText(word).replace(NOT_WORD, "")

private fun cleanPhrase(text: String) =
    text.split(SPACES).map(::cleanWord).filter { it.isNotEmpty() }

/**
 * Busca la palabra clave («Oye James», «Hola auto»…). Devuelve lo que se dijo después, que puede ser
 * un texto vacío, o null si no se dijo la palabra clave.
 */
fun wakeCommand(text: String): String? {
    val words = text.trim().split(SPACES)
    val clean = words.map(::cleanWord)
    for (i in clean.indices) {
        val next = clean.getOrNull(i + 1)
        val length = when {
            clean[i] == "autoiajm" -> 1
            clean[i] == "auto" && next == "iajm" -> 2
            clean[i] in GREETINGS && next in NAMES -> 2
            // A veces «James» se entiende como «Jaime», pero «hola, Jaime» suele ser para otra persona.
            clean[i] == "oye" && next == "jaime" -> 2
            else -> continue
        }
        return words.drop(i + length).joinToString(" ")
    }
    return null
}

/** «Adiós», «ya, gracias, eso es todo»… pero no una frase más larga que contenga esas palabras. */
fun isFarewell(text: String): Boolean =
    cleanPhrase(text).filterNot { it in FAREWELL_FILLERS }.joinToString(" ") in FAREWELLS

fun isRepeat(text: String): Boolean = cleanPhrase(text).joinToString(" ") in REPEATS

/** Solo una confirmación clara: «sí, pero cámbialo» no lo es. */
fun isYes(text: String): Boolean =
    cleanPhrase(text).let { words -> words.any { it in YES } && words.all { it in YES || it in YES_FILLERS } }

fun isNo(text: String): Boolean =
    cleanPhrase(text).let { words -> words.any { it in NO - "gracias" - "mejor" - "lo" } && words.all { it in NO } }

/** Quita lo que suena mal leído en voz alta: emojis y signos de formato. */
fun forSpeech(text: String): String = text.replace(NOT_SPOKEN, "").trim()

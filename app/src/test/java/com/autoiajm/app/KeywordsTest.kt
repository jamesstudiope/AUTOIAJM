package com.autoiajm.app

import com.autoiajm.app.speech.forSpeech
import com.autoiajm.app.speech.isFarewell
import com.autoiajm.app.speech.isNo
import com.autoiajm.app.speech.isRepeat
import com.autoiajm.app.speech.isYes
import com.autoiajm.app.speech.wakeCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordsTest {
    @Test
    fun `reconoce la palabra clave y lo que se dice despues`() {
        assertEquals("", wakeCommand("Oye James"))
        assertEquals("", wakeCommand("hola auto"))
        assertEquals("¿Qué hora es?", wakeCommand("Oye, James, ¿Qué hora es?"))
        assertEquals("cuéntame un chiste", wakeCommand("bueno hey jeims cuéntame un chiste"))
        assertEquals("ayuda", wakeCommand("AUTOIAJM ayuda"))
        assertEquals("qué tal", wakeCommand("oye Jaime qué tal"))
    }

    @Test
    fun `no se activa con otras frases`() {
        listOf("", "hola", "James Rodríguez metió un gol", "voy en auto", "hola jaime", "oye").forEach {
            assertNull(it, wakeCommand(it))
        }
    }

    @Test
    fun `distingue una despedida de una frase normal`() {
        listOf("Adiós", "adiós James", "Ya, gracias, eso es todo.", "chau", "hasta luego", "para").forEach {
            assertTrue(it, isFarewell(it))
        }
        listOf("", "gracias", "para qué sirve", "cómo se dice adiós en inglés", "silencio en la sala").forEach {
            assertFalse(it, isFarewell(it))
        }
    }

    @Test
    fun `reconoce cuando se pide repetir`() {
        assertTrue(isRepeat("¿Qué dijiste?"))
        assertTrue(isRepeat("Repite"))
        assertFalse(isRepeat("repite conmigo esta oración"))
    }

    @Test
    fun `solo confirma con un si claro`() {
        listOf("Sí", "sí, envíalo", "Sí por favor", "dale", "de acuerdo", "ok hazlo").forEach { assertTrue(it, isYes(it)) }
        listOf("", "no", "sí, pero cámbialo", "no lo envíes", "por favor", "quizás sí", "ya").forEach {
            assertFalse(it, isYes(it))
        }
        listOf("no", "No gracias", "no lo envíes", "cancela", "mejor no").forEach { assertTrue(it, isNo(it)) }
        listOf("no, dile que mañana", "gracias", "sí").forEach { assertFalse(it, isNo(it)) }
    }

    @Test
    fun `no lee emojis ni signos de formato`() {
        assertEquals("¡Hola! Muy bien, 5 + 5 son 10.", forSpeech("**¡Hola!** Muy bien, 5 + 5 son 10. 😀☀️"))
        assertEquals("", forSpeech("👍"))
    }
}

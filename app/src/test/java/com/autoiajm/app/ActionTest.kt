package com.autoiajm.app

import com.autoiajm.app.assistant.Action
import com.autoiajm.app.assistant.Contact
import com.autoiajm.app.assistant.ContactMatch
import com.autoiajm.app.assistant.Reply
import com.autoiajm.app.assistant.pickContact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionTest {
    @Test
    fun `entiende las ordenes`() {
        assertEquals(
            Reply("Claro.", Action.Message("mamá", "Ya llego", sms = false)),
            Reply.parse("""{"respuesta":"Claro.","accion":{"tipo":"whatsapp","nombre":"mamá","texto":"Ya llego"}}""")
        )
        assertEquals(
            Action.OpenApp("YouTube"),
            Reply.parse("""{"respuesta":"Abro YouTube.","accion":{"tipo":"abrir_app","nombre":"YouTube"}}""").action
        )
    }

    @Test
    fun `no hace nada si la orden esta incompleta o no es valida`() {
        listOf(
            """{"respuesta":"Hola"}""",
            """{"respuesta":"Hola","accion":null}""",
            """{"respuesta":"¿A quién?","accion":{"tipo":"whatsapp","texto":"Ya llego"}}""",
            """{"respuesta":"Listo","accion":{"tipo":"alarma","hora":25}}""",
            """{"respuesta":"Listo","accion":{"tipo":"borrar_todo"}}"""
        ).forEach { assertNull(it, Reply.parse(it).action) }
        assertEquals(Reply("Hola, ¿qué tal?"), Reply.parse("Hola, ¿qué tal?"))
    }

    @Test
    fun `elige el contacto solo si no hay duda`() {
        val contacts = listOf(
            Contact("Mamá", "1"), Contact("María López", "2"), Contact("María Pérez", "3"),
            Contact("José Trabajo", "4"), Contact("José Trabajo", "5"), Contact("Mariano", "6")
        )
        fun found(who: String) = (pickContact(contacts, who) as? ContactMatch.Found)?.contact?.number
        assertEquals("1", found("mi mamá"))
        assertEquals("3", found("maria perez"))
        assertEquals("4", found("José"))
        assertNull(found("María"))
        assertNull(found("Pedro"))
        assertNull(found("rian"))
        assertTrue((pickContact(contacts, "maría") as ContactMatch.Unclear).message.contains("María López, María Pérez"))
    }
}

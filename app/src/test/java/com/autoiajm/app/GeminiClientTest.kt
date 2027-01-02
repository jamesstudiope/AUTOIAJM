package com.autoiajm.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.autoiajm.app.data.ChatRepository
import com.autoiajm.app.data.local.AppPreferences
import com.autoiajm.app.data.local.AutoIajmDatabase
import com.autoiajm.app.data.local.MemoryEntity
import com.autoiajm.app.data.remote.Content
import com.autoiajm.app.data.remote.GeminiClient
import com.autoiajm.app.data.remote.GeminiException
import com.autoiajm.app.data.remote.Part
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GeminiClientTest {
    private val context = ApplicationProvider.getApplicationContext<AutoIajmApp>()
    private val server = MockWebServer()
    private val preferences = AppPreferences(context)
    private lateinit var client: GeminiClient
    private val question = listOf(Content(listOf(Part(text = "hola")), "user"))

    @Before
    fun setUp() {
        server.start()
        preferences.saveGemini("clave-de-prueba", "")
        client = GeminiClient(preferences, server.url("/").toString())
    }

    @After
    fun tearDown() = server.shutdown()

    private fun enqueue(body: String, code: Int = 200) =
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))

    private fun failure(): String =
        assertThrows(GeminiException::class.java) { runBlocking { client.generate(question) } }.message!!

    @Test
    fun `une las partes de texto y omite el razonamiento`() = runBlocking {
        enqueue("""{"candidates":[{"content":{"parts":[{"text":"pienso","thought":true},{"text":"Ho"},{"text":"la"}]}}]}""")
        assertEquals("Hola", client.generate(question))

        val request = server.takeRequest()
        assertEquals("/v1beta/models/gemini-3.5-flash-lite:generateContent", request.path)
        assertEquals("clave-de-prueba", request.getHeader("x-goog-api-key"))
    }

    @Test
    fun `explica los errores`() {
        enqueue("""{"error":{"message":"API key not valid. Please pass a valid API key."}}""", 400)
        assertTrue(failure().contains("rechazó la clave"))
        enqueue("", 404)
        assertTrue(failure().contains("no está disponible"))
        enqueue("", 429)
        assertTrue(failure().contains("límite"))
        enqueue("""{"promptFeedback":{"blockReason":"SAFETY"}}""")
        assertTrue(failure().contains("SAFETY"))
        enqueue("<html>")
        assertTrue(failure().contains("no se pudo leer"))
        preferences.saveGemini("", "")
        assertTrue(failure().contains("Falta la clave"))
    }

    @Test
    fun `el chat envia historial y memoria y guarda la respuesta`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AutoIajmDatabase::class.java).build()
        val chat = ChatRepository(db.chatDao(), db.memoryDao(), client)
        db.memoryDao().insertMemory(MemoryEntity(title = "Café", content = "sin azúcar"))
        enqueue("""{"candidates":[{"content":{"parts":[{"text":"Hola"}]}}]}""")
        enqueue("""{"candidates":[{"content":{"parts":[{"text":"Adiós"}]}}]}""")
        chat.addUserMessage("uno")
        chat.addReply(chat.reply().text)
        chat.addUserMessage("dos")
        chat.addReply(chat.reply().text)

        server.takeRequest()
        val body = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
        assertEquals(
            listOf("user", "model", "user"),
            body.getAsJsonArray("contents").map { it.asJsonObject["role"].asString }
        )
        assertTrue(body["systemInstruction"].toString().contains("sin azúcar"))
        assertEquals(listOf("uno", "Hola", "dos", "Adiós"), chat.messages.first().map { it.text })
        db.close()
    }
}

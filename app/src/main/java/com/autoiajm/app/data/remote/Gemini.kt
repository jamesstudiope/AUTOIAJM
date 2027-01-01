package com.autoiajm.app.data.remote

import android.util.Base64
import com.autoiajm.app.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Un mensaje de la conversación, tal como lo ve Gemini. */
data class Turno(val texto: String, val esUsuario: Boolean)

/** El mensaje ya está escrito para la persona que usa la app. */
class ErrorGemini(mensaje: String) : Exception(mensaje)

object Gemini {
    private const val MODELO = "gemini-3.5-flash-lite"

    /** Devuelve el texto de la respuesta o lanza [ErrorGemini]. */
    suspend fun pedir(
        clave: String,
        turnos: List<Turno>,
        instrucciones: String,
        imagenJpeg: ByteArray? = null,
        enJson: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        if (clave.isBlank()) throw ErrorGemini("Falta tu clave de Gemini. Ponla en Ajustes, arriba a la derecha.")
        try {
            leer(enviar(clave, cuerpo(turnos, instrucciones, imagenJpeg, enJson)))
        } catch (_: UnknownHostException) {
            throw ErrorGemini("No hay internet. Revisa tu conexión e intenta otra vez.")
        } catch (_: IOException) {
            throw ErrorGemini("La conexión falló. Intenta otra vez.")
        } catch (_: JSONException) {
            throw ErrorGemini("Gemini respondió algo que no entendí. Intenta otra vez.")
        }
    }

    private fun cuerpo(turnos: List<Turno>, instrucciones: String, imagen: ByteArray?, enJson: Boolean): JSONObject {
        val contenidos = JSONArray()
        turnos.forEachIndexed { i, turno ->
            val partes = JSONArray()
            if (imagen != null && i == turnos.lastIndex) {
                partes.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", Base64.encodeToString(imagen, Base64.NO_WRAP))
                    )
                )
            }
            partes.put(JSONObject().put("text", turno.texto))
            contenidos.put(JSONObject().put("role", if (turno.esUsuario) "user" else "model").put("parts", partes))
        }
        val cuerpo = JSONObject()
            .put("contents", contenidos)
            .put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", instrucciones)))
            )
        if (enJson) cuerpo.put("generationConfig", JSONObject().put("response_mime_type", "application/json"))
        return cuerpo
    }

    private fun enviar(clave: String, cuerpo: JSONObject): String {
        val url = URL("${BuildConfig.GEMINI_URL}/v1beta/models/$MODELO:generateContent")
        val conexion = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", clave) // En la cabecera, para que no quede en la dirección.
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 60_000
        }
        try {
            conexion.outputStream.use { it.write(cuerpo.toString().toByteArray()) }
            val codigo = conexion.responseCode
            if (codigo in 200..299) return conexion.inputStream.bufferedReader().use { it.readText() }
            val detalle = conexion.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            throw ErrorGemini(explicar(codigo, detalle))
        } finally {
            conexion.disconnect()
        }
    }

    private fun explicar(codigo: Int, detalle: String): String = when {
        codigo == 400 && "API key" in detalle || codigo == 401 || codigo == 403 ->
            "Gemini no aceptó tu clave. Revísala en Ajustes."
        codigo == 404 -> "El modelo $MODELO ya no está disponible. Hay que actualizar la app."
        codigo == 429 -> "Llegaste al límite gratis de Gemini. Espera un momento e intenta otra vez."
        codigo >= 500 -> "Gemini está ocupado. Intenta otra vez en un momento."
        else -> "Gemini no pudo responder (error $codigo)."
    }

    private fun leer(respuesta: String): String {
        val candidato = JSONObject(respuesta).optJSONArray("candidates")?.optJSONObject(0)
        val partes = candidato?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
        val texto = (0 until partes.length())
            .map { partes.getJSONObject(it) }
            .filterNot { it.optBoolean("thought") }
            .joinToString("") { it.optString("text") }
            .trim()
        if (texto.isEmpty()) throw ErrorGemini("Gemini no quiso responder a eso. Pregúntalo de otra forma.")
        return texto
    }
}

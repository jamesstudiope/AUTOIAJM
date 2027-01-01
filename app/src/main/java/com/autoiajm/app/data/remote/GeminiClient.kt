package com.autoiajm.app.data.remote

import com.autoiajm.app.BuildConfig
import com.autoiajm.app.data.local.AppPreferences
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.stream.MalformedJsonException
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Error con un mensaje listo para mostrar al usuario. */
class GeminiException(message: String) : Exception(message)

class GeminiClient(
    private val preferences: AppPreferences,
    baseUrl: String = BuildConfig.GEMINI_URL
) {
    private val service: GeminiApiService = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build()
        )
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GeminiApiService::class.java)

    /** Devuelve el texto de la respuesta o lanza [GeminiException]. */
    suspend fun generate(
        contents: List<Content>,
        system: String? = null,
        jsonSchema: Map<String, Any>? = null
    ): String {
        val apiKey = preferences.apiKey.value
        val model = preferences.model.value
        if (apiKey.isBlank()) {
            throw GeminiException("Falta la clave de Gemini. Guárdala en Ajustes.")
        }
        // OkHttp rechaza con una excepción las cabeceras que no son ASCII imprimible.
        if (apiKey.any { it !in '!'..'~' }) {
            throw GeminiException("La clave de Gemini contiene caracteres no válidos. Cópiala de nuevo en Ajustes.")
        }

        val request = GeminiRequest(
            contents = contents,
            systemInstruction = system?.let { Content(listOf(Part(text = it))) },
            generationConfig = jsonSchema?.let { GenerationConfig("application/json", it) }
        )
        val response = try {
            service.generateContent(apiKey, model, request)
        } catch (e: HttpException) {
            throw GeminiException(describeHttpError(e.code(), e.response()?.errorBody()?.string(), model))
        } catch (e: JsonParseException) {
            throw GeminiException("Gemini devolvió una respuesta que no se pudo leer.")
        } catch (e: MalformedJsonException) { // Es un IOException, pero no un fallo de conexión.
            throw GeminiException("Gemini devolvió una respuesta que no se pudo leer.")
        } catch (e: IOException) {
            throw GeminiException("No se pudo conectar con Gemini. Revisa tu conexión a internet.")
        }

        val candidate = response.candidates?.firstOrNull()
        val text = candidate?.content?.parts.orEmpty()
            .filter { it.thought != true }
            .mapNotNull { it.text }
            .joinToString("")
            .trim()
        if (text.isEmpty()) {
            val reason = response.promptFeedback?.blockReason ?: candidate?.finishReason
            throw GeminiException("Gemini no devolvió texto" + (reason?.let { " (motivo: $it)." } ?: "."))
        }
        return text
    }

    private fun describeHttpError(code: Int, body: String?, model: String): String {
        val detail = runCatching {
            JsonParser.parseString(body).asJsonObject.getAsJsonObject("error").get("message").asString
        }.getOrNull().orEmpty()
        return when {
            code == 401 || code == 403 || detail.contains("API key", ignoreCase = true) ->
                "Gemini rechazó la clave. Revísala en Ajustes."
            code == 404 -> "El modelo «$model» no está disponible. Cámbialo en Ajustes."
            code == 429 -> "Has alcanzado el límite de uso de Gemini. Espera un momento y reinténtalo."
            code >= 500 -> "Gemini no está disponible ahora mismo (error $code). Reinténtalo en unos minutos."
            else -> "Gemini respondió con el error $code. $detail".trim()
        }
    }
}

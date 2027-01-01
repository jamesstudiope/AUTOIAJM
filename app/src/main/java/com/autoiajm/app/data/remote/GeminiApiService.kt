package com.autoiajm.app.data.remote

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

data class GeminiRequest(
    val contents: List<Content>,
    val systemInstruction: Content? = null,
    val generationConfig: GenerationConfig? = null
)

data class GenerationConfig(
    val responseMimeType: String? = null,
    val responseJsonSchema: Map<String, Any>? = null
)

data class Content(val parts: List<Part>?, val role: String? = null)

data class Part(
    val text: String? = null,
    val inlineData: InlineData? = null,
    val thought: Boolean? = null
)

data class InlineData(val mimeType: String, val data: String)

data class GeminiResponse(val candidates: List<Candidate>?, val promptFeedback: PromptFeedback?)
data class Candidate(val content: Content?, val finishReason: String?)
data class PromptFeedback(val blockReason: String?)

interface GeminiApiService {
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Header("x-goog-api-key") apiKey: String,
        @Path("model") model: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

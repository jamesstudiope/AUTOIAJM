package com.autoiajm.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("autoiajm_prefs", Context.MODE_PRIVATE)

    private val _apiKey = MutableStateFlow(prefs.getString(KEY_API, "").orEmpty().trim())
    val apiKey: StateFlow<String> = _apiKey

    private val _model = MutableStateFlow(
        prefs.getString(KEY_MODEL, "").orEmpty().ifBlank { DEFAULT_MODEL }
    )
    val model: StateFlow<String> = _model

    /** El usuario quiere que la app espere la palabra clave. */
    var wakeEnabled: Boolean
        get() = prefs.getBoolean(KEY_WAKE, false)
        set(value) = prefs.edit().putBoolean(KEY_WAKE, value).apply()

    fun saveGemini(apiKey: String, model: String) {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().removePrefix("models/").ifBlank { DEFAULT_MODEL }
        prefs.edit().putString(KEY_API, cleanKey).putString(KEY_MODEL, cleanModel).apply()
        _apiKey.value = cleanKey
        _model.value = cleanModel
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
        private const val KEY_API = "gemini_api_key"
        private const val KEY_WAKE = "wake_enabled"
        private const val KEY_MODEL = "gemini_model"
    }
}

package com.autoiajm.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autoiajm.app.app
import com.autoiajm.app.data.remote.GeminiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Conversación compartida por las pantallas Inicio, Asistente y Voz. */
class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = application.app.chat
    private val assistant = application.app.assistant

    val messages = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** Devuelve false si todavía se está esperando la respuesta anterior. */
    fun send(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty() || _sending.value) return false
        request(clean)
        return true
    }

    /** Vuelve a pedir la respuesta al último mensaje. */
    fun retry() {
        if (!_sending.value) request(null)
    }

    private fun request(text: String?) {
        _sending.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                assistant.ask(text).perform?.invoke()
            } catch (e: GeminiException) {
                _error.value = e.message
            } finally {
                _sending.value = false
            }
        }
    }

    fun clear() {
        if (_sending.value) return
        _error.value = null
        viewModelScope.launch { repository.clear() }
    }
}

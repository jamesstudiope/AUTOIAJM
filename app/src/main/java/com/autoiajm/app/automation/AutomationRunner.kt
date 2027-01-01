package com.autoiajm.app.automation

import com.autoiajm.app.services.AutoIajmAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Ejecuta un plan aprobado. Sigue activo aunque la app pase a segundo plano. */
class AutomationRunner(private val scope: CoroutineScope) {
    data class State(
        val running: Boolean = false,
        /** Pasos completados. */
        val completed: Int = 0,
        val message: String? = null,
        val failed: Boolean = false
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    private var job: Job? = null

    fun run(steps: List<AutomationStep>) {
        if (_state.value.running || steps.isEmpty()) return
        _state.value = State(running = true)
        job = scope.launch {
            steps.forEachIndexed { index, step ->
                val service = AutoIajmAccessibilityService.instance.value
                val error = when {
                    step.action == StepAction.WAIT -> {
                        delay(step.seconds * 1000L)
                        null
                    }
                    service == null -> "El servicio de accesibilidad se ha desactivado."
                    else -> service.perform(step)
                }
                if (error != null) {
                    finish(State(completed = index, failed = true, message = "Paso ${index + 1}: $error"))
                    return@launch
                }
                _state.value = _state.value.copy(completed = index + 1)
                delay(STEP_PAUSE_MS)
            }
            finish(State(completed = steps.size, message = "Tarea completada."))
        }
    }

    fun stop() {
        if (!_state.value.running) return
        job?.cancel()
        finish(_state.value.copy(running = false, failed = true, message = "Tarea detenida."))
    }

    fun reset() {
        if (!_state.value.running) _state.value = State()
    }

    private fun finish(result: State) {
        _state.value = result
        AutoIajmAccessibilityService.instance.value?.announce(result.message.orEmpty())
    }

    private companion object {
        const val STEP_PAUSE_MS = 700L
    }
}

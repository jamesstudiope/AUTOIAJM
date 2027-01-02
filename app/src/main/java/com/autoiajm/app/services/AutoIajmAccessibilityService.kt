package com.autoiajm.app.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.autoiajm.app.automation.AutomationStep
import com.autoiajm.app.automation.StepAction
import com.autoiajm.app.automation.findApp
import com.autoiajm.app.automation.matchScore
import com.autoiajm.app.automation.normalizeText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Ejecuta en pantalla los pasos que el usuario ha aprobado, en la sección «Auto» o de palabra. */
class AutoIajmAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        _instance.value = this
    }

    // Solo se actúa a petición del usuario; no se registra lo que ocurre en pantalla.
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        _instance.value = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (_instance.value === this) _instance.value = null
        super.onDestroy()
    }

    fun announce(message: String) {
        if (message.isNotBlank()) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    /** Devuelve null si el paso ha ido bien, o el motivo del fallo. */
    suspend fun perform(step: AutomationStep): String? = when (step.action) {
        StepAction.OPEN_APP -> openApp(step.target)
        StepAction.TAP -> retry("no encuentro «${step.target}» en pantalla.") { tap(step.target) }
        StepAction.TYPE -> retry("no encuentro un campo donde escribir.") { type(step.target, step.text) }
        StepAction.ENTER -> retry("no se pudo pulsar Intro en este campo.") { pressEnter() }
        StepAction.SCROLL_DOWN ->
            retry("no hay nada que desplazar hacia abajo.") { scroll(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) }
        StepAction.SCROLL_UP ->
            retry("no hay nada que desplazar hacia arriba.") { scroll(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) }
        StepAction.BACK -> global(GLOBAL_ACTION_BACK)
        StepAction.HOME -> global(GLOBAL_ACTION_HOME)
        StepAction.NOTIFICATIONS -> global(GLOBAL_ACTION_NOTIFICATIONS)
        StepAction.WAIT -> {
            delay(step.seconds * 1000L)
            null
        }
    }

    private fun global(action: Int): String? =
        if (performGlobalAction(action)) null else "el sistema rechazó la acción."

    /** La pantalla puede tardar en cargar: reintenta durante unos segundos. */
    private suspend fun retry(error: String, block: () -> Boolean): String? {
        repeat(RETRIES) {
            if (block()) return null
            delay(RETRY_DELAY_MS)
        }
        return error
    }

    private fun openApp(name: String): String? {
        val intent = findApp(this, name) ?: return "no encuentro ninguna app llamada «$name»."
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return null
    }

    private fun tap(target: String): Boolean {
        val node = visibleNodes()
            .map { it to it.score(target) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first ?: return false
        val clickable = generateSequence(node) { it.parent }.firstOrNull { it.isClickable && it.isEnabled }
        return clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true || tapCenter(node)
    }

    /**
     * Pulsa Enviar en [app] cuando [message] ya está escrito. Devuelve true solo si después el mensaje
     * ha salido del campo de texto.
     */
    suspend fun pressSend(app: String, message: String): Boolean {
        val expected = normalizeText(message)
        fun nodes() = if (rootInActiveWindow?.packageName == app) visibleNodes() else emptyList()
        fun isWritten() = nodes().any { it.isEditable && normalizeText(it.text).contains(expected) }

        val pressed = retry("") {
            isWritten() && nodes()
                .filter { it.isEnabled && it.isClickable && !it.isEditable }
                .firstOrNull { it.viewIdResourceName == "$app:id/send" || it.saysSend() }
                ?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        } == null
        return pressed && retry("") { nodes().any { it.isEditable } && !isWritten() } == null
    }

    private fun AccessibilityNodeInfo.saysSend(): Boolean =
        listOf(contentDescription, text).any { label ->
            normalizeText(label).let { it.startsWith("enviar") || it.startsWith("send ") || it == "send" }
        }

    private fun tapCenter(node: AccessibilityNodeInfo): Boolean {
        val bounds = Rect().also(node::getBoundsInScreen)
        if (bounds.isEmpty || bounds.centerX() < 0 || bounds.centerY() < 0) return false
        val path = Path().apply { moveTo(bounds.exactCenterX(), bounds.exactCenterY()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 50))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun type(target: String, text: String): Boolean {
        val fields = visibleNodes().filter { it.isEditable && it.isEnabled && !it.isPassword }
        val labelled = if (target.isBlank()) null else fields
            .map { it to it.score(target) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
        val field = labelled ?: fields.firstOrNull { it.isFocused } ?: fields.singleOrNull() ?: return false
        field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val arguments = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    }

    private fun pressEnter(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val field = visibleNodes().firstOrNull { it.isEditable && it.isFocused } ?: return false
        return field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
    }

    private fun scroll(action: Int): Boolean =
        visibleNodes().filter { it.isScrollable }.any { it.performAction(action) }

    private fun AccessibilityNodeInfo.score(target: String): Int =
        maxOf(matchScore(text, target), matchScore(contentDescription, target), matchScore(hintText, target))

    private fun visibleNodes(): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        rootInActiveWindow?.let(pending::add)
        while (pending.isNotEmpty() && result.size < MAX_NODES) {
            val node = pending.removeFirst()
            if (node.isVisibleToUser) result += node
            for (i in 0 until node.childCount) node.getChild(i)?.let(pending::add)
        }
        return result
    }

    companion object {
        private const val RETRIES = 12
        private const val RETRY_DELAY_MS = 500L
        private const val MAX_NODES = 3000

        private val _instance = MutableStateFlow<AutoIajmAccessibilityService?>(null)

        /** Servicio conectado, o null si el usuario no lo ha activado. */
        val instance: StateFlow<AutoIajmAccessibilityService?> = _instance
    }
}

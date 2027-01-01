package com.autoiajm.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class NavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `cada boton del menu abre su pantalla`() {
        mapOf(
            "Asistente" to "Asistente",
            "Visión" to "Visión de pantalla",
            "Auto" to "Automatización",
            "Memoria" to "Memoria",
            "Voz" to "Voz",
            "Ajustes" to "Ajustes"
        ).forEach { (button, title) ->
            rule.onNodeWithContentDescription(button).performScrollTo().performClick()
            rule.onNodeWithContentDescription("Volver").assertIsDisplayed()
            rule.onNodeWithText(title).assertIsDisplayed()
            rule.onNodeWithContentDescription("Volver").performClick()
            rule.onNodeWithText("¡Hola! 👋").assertIsDisplayed()
        }
    }

    @Test
    fun `sin clave el chat lo explica y permite reintentar`() {
        rule.onNodeWithText("Para empezar, guarda tu clave de Gemini.").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performTextInput("Buenos días")
        rule.onNodeWithContentDescription("Enviar").performClick()
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasText("Falta la clave de Gemini", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Buenos días").assertIsDisplayed()
        rule.onNodeWithText("Reintentar").assertIsDisplayed()
    }

    @Test
    fun `guarda y borra una memoria`() {
        rule.onNodeWithContentDescription("Memoria").performScrollTo().performClick()
        rule.onNodeWithText("Título").performTextInput("Café")
        rule.onNodeWithText("Qué debo recordar").performTextInput("Sin azúcar")
        rule.onNodeWithText("Guardar").performClick()
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasText("Sin azúcar")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("Borrar Café").performClick()
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasText("Todavía no has guardado nada.")).fetchSemanticsNodes().isNotEmpty()
        }
    }
}

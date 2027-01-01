package com.autoiajm.app

import com.autoiajm.app.automation.AutomationPlanner
import com.autoiajm.app.automation.AutomationStep
import com.autoiajm.app.automation.StepAction
import com.autoiajm.app.automation.matchScore
import com.autoiajm.app.data.remote.GeminiException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationPlannerTest {
    @Test
    fun `convierte el JSON en pasos`() {
        val steps = AutomationPlanner.parse(
            """{"steps":[{"action":"open_app","target":"Reloj"},{"action":"type","text":"hola"},{"action":"wait","seconds":99}]}"""
        )
        assertEquals(
            listOf(
                AutomationStep(StepAction.OPEN_APP, "Reloj"),
                AutomationStep(StepAction.TYPE, text = "hola"),
                AutomationStep(StepAction.WAIT, seconds = 10)
            ),
            steps
        )
    }

    @Test
    fun `muestra el motivo cuando no hay pasos`() {
        val error = assertThrows(GeminiException::class.java) {
            AutomationPlanner.parse("""{"steps":[],"problem":"No hago pagos."}""")
        }
        assertEquals("No hago pagos.", error.message)
    }

    @Test
    fun `rechaza planes no validos`() {
        listOf(
            "esto no es JSON",
            "",
            """{"steps":[{"action":"formatear"}]}""",
            """{"steps":[{"action":"tap"}]}""",
            """{"steps":[{"action":"type","target":"Buscar"}]}""",
            """{"steps":[${List(21) { """{"action":"back"}""" }.joinToString()}]}"""
        ).forEach { json ->
            assertThrows(json, GeminiException::class.java) { AutomationPlanner.parse(json) }
        }
    }

    @Test
    fun `compara textos sin acentos y prefiere la coincidencia exacta`() {
        assertEquals(3, matchScore("Configuración", "configuracion"))
        assertTrue(matchScore("Cámara", "camara") > matchScore("Cámara frontal", "camara"))
        assertEquals(0, matchScore(null, "camara"))
        assertEquals(0, matchScore("Cámara", ""))
    }
}

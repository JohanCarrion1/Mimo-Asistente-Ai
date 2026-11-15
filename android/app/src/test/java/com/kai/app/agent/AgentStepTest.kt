package com.kai.app.agent

import org.junit.Assert.*
import org.junit.Test

class AgentStepTest {
    @Test fun interpretsStructuredStepRatherThanMatchingUserPhrases() {
        val step = AgentStep.parse("""{"action":"click","node":12,"explanation":"Abrir la conversación que solicitaste"}""")
        assertEquals("click", step.action)
        assertEquals(12, step.node)
    }
    @Test fun acceptsFencedModelOutput() {
        assertEquals("ask", AgentStep.parse("```json\n{\"action\":\"ask\",\"explanation\":\"¿A qué contacto?\"}\n```").action)
    }
    @Test fun rejectsUnknownActionsAndInvalidTargets() {
        for (raw in listOf(
            """{"action":"shell","explanation":"Ejecutar código"}""",
            """{"action":"click","node":-1,"explanation":"Pulsar"}""",
            """{"action":"click","node":160,"explanation":"Pulsar"}""",
            """{"action":"open","value":"https://example.com","explanation":"Abrir"}""",
            """{"action":"click","node":1}"""
        )) {
            try { AgentStep.parse(raw); fail("No debe ejecutarse un plan inválido") }
            catch (_: IllegalArgumentException) { }
        }
    }
    @Test fun completionRequiresVisibleEvidence() {
        try { AgentStep.parse("""{"action":"done","explanation":"Terminado"}"""); fail("Falta evidencia") }
        catch (_: IllegalArgumentException) { }
        assertEquals("Resultado visible", AgentStep.parse("""{"action":"done","explanation":"Terminado","evidence":"Resultado visible"}""").evidence)
    }
    @Test fun supportsWaitingAndKeyboardActionsWithoutUserCommandTemplates() {
        assertEquals("wait", AgentStep.parse("""{"action":"wait","explanation":"Esperar la carga"}""").action)
        assertEquals("enter", AgentStep.parse("""{"action":"enter","node":2,"explanation":"Buscar el texto escrito"}""").action)
    }
    @Test fun directToolsRequireUnambiguousParameters() {
        assertEquals("on", AgentStep.parse("""{"action":"flashlight","value":"on","explanation":"Encender la linterna"}""").value)
        assertEquals("time", AgentStep.parse("""{"action":"time","explanation":"Consultar la hora del teléfono"}""").action)
        try { AgentStep.parse("""{"action":"flashlight","value":"toggle","explanation":"Cambiar linterna"}"""); fail("No debe alternar a ciegas") }
        catch (_: IllegalArgumentException) { }
    }
}

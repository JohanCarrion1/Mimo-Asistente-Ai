package com.kai.app.agent

import com.google.gson.JsonParser

/** Reject malformed plans before exposing any interaction to the service. */
data class AgentStep(val action: String, val node: Int, val value: String, val explanation: String, val evidence: String = "") {
    companion object {
        fun parse(raw: String): AgentStep {
            val json = JsonParser.parseString(raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()).asJsonObject
            val action = json.get("action")?.asString.orEmpty()
            val node = json.get("node")?.asInt ?: -1
            val value = json.get("value")?.asString.orEmpty()
            val explanation = json.get("explanation")?.asString.orEmpty().trim()
            require(action in setOf("answer", "done", "ask", "open", "click", "longClick", "type", "enter", "scroll", "scrollBack", "scrollLeft", "scrollRight", "wait", "back", "home")) { "La IA devolvió una acción no admitida" }
            require(explanation.isNotEmpty()) { "La IA debe explicar el paso antes de solicitar aprobación" }
            if (action in setOf("click", "longClick", "type", "enter", "scroll", "scrollBack", "scrollLeft", "scrollRight")) require(node in 0..159) { "Elemento de pantalla inválido" }
            if (action == "open") require(value.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) { "Paquete de aplicación inválido" }
            require(value.length <= 5000) { "El texto propuesto es demasiado largo" }
            val evidence = json.get("evidence")?.asString.orEmpty().trim()
            if (action == "done") require(evidence.isNotEmpty()) { "Falta evidencia visible del resultado" }
            return AgentStep(action, node, value, explanation, evidence)
        }
    }
}

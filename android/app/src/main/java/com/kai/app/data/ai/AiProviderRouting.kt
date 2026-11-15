package com.kai.app.data.ai

class ProviderMismatchException(val expected: String) : IllegalArgumentException("Proveedor de la clave no coincide")

object AiProviderRouting {
    fun detect(raw: String): String? {
        val key = AiEndpoint.key(raw)
        return when {
            key.startsWith("nvapi-") -> "nvidia"
            key.startsWith("sk-or-") -> "openrouter"
            key.startsWith("sk-ant-") -> "anthropic"
            key.startsWith("AIza") -> "gemini"
            key.startsWith("sk-proj-") || key.startsWith("sk-svcacct-") -> "openai"
            else -> null
        }
    }
    fun validate(provider: String, raw: String, endpoint: String, protocol: String) {
        val detected = detect(raw) ?: return
        val host = runCatching { java.net.URI(endpoint).host }.getOrNull().orEmpty().lowercase()
        val destination = when {
            host == "generativelanguage.googleapis.com" -> "gemini"
            host == "api.anthropic.com" -> "anthropic"
            host == "api.openai.com" -> "openai"
            host == "openrouter.ai" -> "openrouter"
            host == "integrate.api.nvidia.com" -> "nvidia"
            else -> null
        }
        if (provider != "custom" && detected != provider) throw ProviderMismatchException(detected)
        if (destination != null && destination != detected) throw ProviderMismatchException(detected)
        if (protocol in setOf("gemini", "anthropic") && detected != protocol) throw ProviderMismatchException(detected)
    }
}

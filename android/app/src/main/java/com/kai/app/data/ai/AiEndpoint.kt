package com.kai.app.data.ai

object AiEndpoint {
    fun normalize(provider: String, raw: String, model: String): String {
        if (raw.isBlank()) return ""
        val clean = raw.trim().trimEnd('/')
        val uri = java.net.URI(clean)
        require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null) {
            "El endpoint debe ser HTTPS, sin credenciales ni fragmentos"
        }
        val path = uri.path.orEmpty()
        if (uri.query != null) return clean
        return when {
            provider == "gemini" && path in listOf("", "/v1beta", "/v1beta/models") -> {
                val base = if (path.isEmpty()) "$clean/v1beta" else clean.removeSuffix("/models")
                "$base/models/${model.removePrefix("models/")}:generateContent"
            }
            provider == "anthropic" && path in listOf("", "/v1") -> if (path.isEmpty()) "$clean/v1/messages" else "$clean/messages"
            provider !in listOf("gemini", "anthropic") && path in listOf("", "/v1", "/api/v1") ->
                if (path.isEmpty()) "$clean/v1/chat/completions" else "$clean/chat/completions"
            else -> clean
        }
    }
    fun key(raw: String): String = raw.trim().removeSurrounding("\"").removeSurrounding("'")
        .replaceFirst(Regex("^(?:Authorization|x-api-key|x-goog-api-key):\\s*", RegexOption.IGNORE_CASE), "").trim()
        .replaceFirst(Regex("^Bearer\\s+", RegexOption.IGNORE_CASE), "").trim().removeSurrounding("\"").removeSurrounding("'")
}

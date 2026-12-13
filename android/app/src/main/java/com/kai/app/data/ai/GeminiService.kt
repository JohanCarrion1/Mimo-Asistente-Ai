package com.kai.app.data.ai

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kai.app.BuildConfig
import com.kai.app.data.model.ChatRole
import com.kai.app.data.prefs.KaiPreferences
import com.kai.app.data.model.ChatTurn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Kotlin port of src/ai.ts::askKai. Uses the same Gemini model, system prompt
 * and generation config so behaviour is identical to the web app.
 */
data class AiProfile(val provider: String, val key: String, val model: String, val endpoint: String, val protocol: String)

class GeminiService(private val prefs: KaiPreferences, overrideClient: OkHttpClient? = null) {

    private val client = overrideClient ?: OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .callTimeout(60, TimeUnit.SECONDS)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val transport = AiTransport(client)

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun askKai(
        message: String,
        history: List<ChatTurn> = emptyList(),
        model: String = MODEL,
        temperature: Float = DEFAULT_TEMPERATURE,
        systemPrompt: String = SYSTEM_PROMPT,
        tokenLimit: Int = 400,
        profile: AiProfile = prefs.aiProfile(),
    ): String =
        withContext(Dispatchers.IO) {
            val apiKey = AiEndpoint.key(profile.key.ifBlank {
                if (profile.provider == PROVIDER_GEMINI) BuildConfig.GEMINI_API_KEY else ""
            })
            require(apiKey.none { it.isWhitespace() || it.code < 33 || it.code > 126 }) { "La clave contiene caracteres no válidos; copia solo la clave" }
            if (apiKey.isBlank()) throw IllegalStateException("Falta la API key: configúrala en Ajustes")
            val protocol = profile.protocol
            val info = PROVIDERS.getValue(profile.provider)
            if (profile.provider == "custom") {
                require(profile.model.isNotBlank() && profile.endpoint.isNotBlank()) { "Configura modelo y endpoint para la API personalizada" }
            }
            val target = profile.endpoint.ifBlank { info.endpoint }
            AiProviderRouting.validate(profile.provider, apiKey, target, protocol)
            if (protocol != PROVIDER_GEMINI) {
                return@withContext askOpenAiCompatible(profile, apiKey, message, history, temperature, systemPrompt, tokenLimit)
            }
            val selectedModel = profile.model.ifBlank { model.ifBlank { MODEL } }.removePrefix("models/")
            val endpoint = AiEndpoint.normalize("gemini", profile.endpoint, selectedModel).ifBlank { "https://generativelanguage.googleapis.com/v1beta/models/$selectedModel:generateContent" }
            requireSecureEndpoint(endpoint)

            val contents = JsonArray().apply {
                history.takeLast(10).forEach { turn ->
                    add(turn.toJson())
                }
                add(
                    JsonObject().apply {
                        addProperty("role", "user")
                        add("parts", JsonArray().apply { add(textPart(message)) })
                    },
                )
            }

            val body = JsonObject().apply {
                add(
                    "systemInstruction",
                    JsonObject().apply {
                        add("parts", JsonArray().apply { add(textPart(systemPrompt)) })
                    },
                )
                add("contents", contents)
                add(
                    "generationConfig",
                    JsonObject().apply {
                        addProperty("temperature", temperature.coerceIn(0f, 2f))
                        addProperty("maxOutputTokens", tokenLimit)
                    },
                )
            }

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("Content-Type", "application/json")
                .addHeader("x-goog-api-key", apiKey)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()

            execute(request).use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw AiHttpException("Gemini", response.code)
                }
                extractText(raw)
            }
        }

    suspend fun verify(profile: AiProfile) {
        require(profile.key.isNotBlank()) { "Ingresa tu clave API" }
        askKai("Responde OK", temperature = 0f, systemPrompt = "Responde brevemente.", tokenLimit = 400, profile = profile)
    }

    private suspend fun execute(request: Request): Response = transport.execute(request)

    /** OpenRouter y Mistral usan la API de chat al estilo OpenAI. */
    private suspend fun askOpenAiCompatible(
        profile: AiProfile,
        apiKey: String,
        message: String,
        history: List<ChatTurn>,
        temperature: Float,
        systemPrompt: String,
        tokenLimit: Int,
    ): String {
        val info = PROVIDERS.getValue(profile.provider)
        val messages = JsonArray().apply {
            add(JsonObject().apply {
                addProperty("role", "system")
                addProperty("content", systemPrompt)
            })
            history.takeLast(10).forEach { turn ->
                add(JsonObject().apply {
                    addProperty("role", if (turn.role == ChatRole.KAI) "assistant" else "user")
                    addProperty("content", turn.text)
                })
            }
            add(JsonObject().apply {
                addProperty("role", "user")
                addProperty("content", message)
            })
        }
        val body = JsonObject().apply {
            addProperty("model", profile.model.ifBlank { info.model })
            add("messages", messages)
            addProperty("temperature", temperature.coerceIn(0f, 2f).toDouble())
            addProperty("max_tokens", tokenLimit)
        }
        if (profile.protocol == "anthropic") {
            messages.remove(0)
            body.addProperty("system", systemPrompt)
        }
        val endpoint = AiEndpoint.normalize(profile.protocol, profile.endpoint, profile.model.ifBlank { info.model }).ifBlank { info.endpoint }
        requireSecureEndpoint(endpoint)
        val request = Request.Builder()
            .url(endpoint)
            .addHeader("Content-Type", "application/json")
            .apply {
                if (profile.protocol == "anthropic") {
                    addHeader("x-api-key", apiKey)
                    addHeader("anthropic-version", "2023-06-01")
                } else addHeader("Authorization", "Bearer $apiKey")
            }
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()

        return execute(request).use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw AiHttpException(info.label, response.code)
            }
            if (profile.protocol == "anthropic") {
                JsonParser.parseString(raw).asJsonObject.getAsJsonArray("content")
                    ?.filter { it.asJsonObject.get("type")?.asString == "text" }
                    ?.joinToString("\n") { it.asJsonObject.get("text").asString }.orEmpty()
                    .ifBlank { error("El proveedor no devolvió texto") }
            } else extractOpenAiText(raw)
        }
    }

    private fun requireSecureEndpoint(endpoint: String) {
        val url = java.net.URI(endpoint)
        require(url.scheme == "https" && !url.host.isNullOrBlank() && url.userInfo == null && url.fragment == null) {
            "El endpoint debe ser una URL HTTPS válida sin credenciales ni fragmentos"
        }
    }

    private fun extractOpenAiText(raw: String): String = runCatching {
        val content = JsonParser.parseString(raw).asJsonObject
            .getAsJsonArray("choices")
            ?.firstOrNull()?.asJsonObject
            ?.getAsJsonObject("message")
            ?.get("content")?.asString
        content?.trim()
    }.getOrNull().orEmpty().ifBlank { error("El modelo no devolvió texto; puede haber agotado su límite o bloqueado la respuesta") }

    private fun ChatTurn.toJson(): JsonObject = JsonObject().apply {
        addProperty("role", if (role == ChatRole.KAI) "model" else "user")
        add("parts", JsonArray().apply { add(textPart(text)) })
    }

    private fun textPart(text: String): JsonObject =
        JsonObject().apply { addProperty("text", text) }

    private fun extractText(raw: String): String = runCatching {
        val candidates = JsonParser.parseString(raw).asJsonObject.getAsJsonArray("candidates")
        val first = candidates?.firstOrNull()?.asJsonObject ?: return@runCatching null
        val parts = first.getAsJsonObject("content")?.getAsJsonArray("parts")
        parts?.filter { it.asJsonObject.get("thought")?.asBoolean != true }
            ?.mapNotNull { it.asJsonObject.get("text")?.takeUnless { value -> value.isJsonNull }?.asString }
            ?.joinToString("\n")?.trim()
    }.getOrNull().orEmpty().ifBlank { error("El modelo no devolvió texto; puede haber agotado su límite o bloqueado la respuesta") }

    companion object {
        /** Stable Gemini alias; access is checked using the user's own account. */
        const val MODEL = "gemini-flash-latest"
        const val DEFAULT_TEMPERATURE = 0.8f

        const val PROVIDER_GEMINI = "gemini"
        const val DEFAULT_PROVIDER = PROVIDER_GEMINI

        /** Proveedores de IA disponibles en el login. */
        data class ProviderInfo(val label: String, val endpoint: String, val model: String)

        val PROVIDERS = mapOf(
            PROVIDER_GEMINI to ProviderInfo(
                "Google Gemini",
                "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent",
                MODEL,
            ),
            "openrouter" to ProviderInfo(
                "OpenRouter",
                "https://openrouter.ai/api/v1/chat/completions",
                "openrouter/free",
            ),
            "anthropic" to ProviderInfo("Anthropic", "https://api.anthropic.com/v1/messages", "claude-sonnet-4-5"),
            "nvidia" to ProviderInfo("NVIDIA", "https://integrate.api.nvidia.com/v1/chat/completions", "meta/llama-3.3-70b-instruct"),
            "openai" to ProviderInfo("OpenAI", "https://api.openai.com/v1/chat/completions", "gpt-4.1-mini"),
            "custom" to ProviderInfo("Otra API", "", ""),
            "mistral" to ProviderInfo(
                "Mistral",
                "https://api.mistral.ai/v1/chat/completions",
                "mistral-small-latest",
            ),
        )

        /** Models offered in the AI settings screen (verify before editing). */
        val AVAILABLE_MODELS = listOf(
            "gemini-flash-latest",
            "gemini-pro-latest",
        )

        private val SYSTEM_PROMPT = """
            Eres Mimo, un asistente inteligente, cálido y con personalidad propia.
            Reglas:
            - Responde siempre en el idioma del usuario.
            - Sé breve y natural (máx 2-3 frases), como si hablaras en voz alta.
            - Si no sabes algo, dilo con honestidad y ofrece una alternativa.
            - Puedes sugerir acciones (clima, recordatorios, agenda).
        """.trimIndent()
    }
}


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
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resumeWithException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Kotlin port of src/ai.ts::askKai. Uses the same Gemini model, system prompt
 * and generation config so behaviour is identical to the web app.
 */
class GeminiService(private val prefs: KaiPreferences) {

    private val client = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun askKai(
        message: String,
        history: List<ChatTurn> = emptyList(),
        model: String = MODEL,
        temperature: Float = DEFAULT_TEMPERATURE,
    ): String =
        withContext(Dispatchers.IO) {
            val apiKey = prefs.geminiApiKey.ifBlank {
                if (prefs.aiProvider == PROVIDER_GEMINI) BuildConfig.GEMINI_API_KEY else ""
            }
            if (apiKey.isBlank()) throw IllegalStateException("Falta la API key: pégala en el inicio de sesión")
            if (prefs.aiProvider != PROVIDER_GEMINI) {
                return@withContext askOpenAiCompatible(prefs.aiProvider, apiKey, message, history, temperature)
            }
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/" +
                "${model.ifBlank { MODEL }}:generateContent"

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
                        add("parts", JsonArray().apply { add(textPart(SYSTEM_PROMPT)) })
                    },
                )
                add("contents", contents)
                add(
                    "generationConfig",
                    JsonObject().apply {
                        addProperty("temperature", temperature.coerceIn(0f, 2f))
                        addProperty("maxOutputTokens", 400)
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
                    throw RuntimeException("Gemini ${response.code}: $raw")
                }
                extractText(raw)
            }
        }

    private suspend fun execute(request: Request): Response = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                continuation.resume(response) { _, value, _ -> value.close() }
            }
        })
    }

    /** OpenRouter y Mistral usan la API de chat al estilo OpenAI. */
    private suspend fun askOpenAiCompatible(
        provider: String,
        apiKey: String,
        message: String,
        history: List<ChatTurn>,
        temperature: Float,
    ): String {
        val info = PROVIDERS[provider] ?: PROVIDERS.getValue(DEFAULT_PROVIDER)
        val messages = JsonArray().apply {
            add(JsonObject().apply {
                addProperty("role", "system")
                addProperty("content", SYSTEM_PROMPT)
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
            addProperty("model", info.model)
            add("messages", messages)
            addProperty("temperature", temperature.coerceIn(0f, 2f).toDouble())
            addProperty("max_tokens", 400)
        }
        val request = Request.Builder()
            .url(info.endpoint)
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()

        return execute(request).use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw RuntimeException("${info.label} ${response.code}: $raw")
            }
            extractOpenAiText(raw)
        }
    }

    private fun extractOpenAiText(raw: String): String = runCatching {
        val content = JsonParser.parseString(raw).asJsonObject
            .getAsJsonArray("choices")
            ?.firstOrNull()?.asJsonObject
            ?.getAsJsonObject("message")
            ?.get("content")?.asString
        content?.trim()
    }.getOrNull().orEmpty().ifBlank { "No te entendí, ¿puedes repetirlo?" }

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
        parts?.firstOrNull()?.asJsonObject?.get("text")?.asString?.trim()
    }.getOrNull().orEmpty().ifBlank { "No te entendí, ¿puedes repetirlo?" }

    companion object {
        /**
         * Default model, matching the models available for this API key.
         * `gemini-2.0-flash` and other older models were retired, so this uses a
         * current, working generation (verified against the API).
         */
        const val MODEL = "gemini-3.5-flash"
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
                "qwen/qwen3.8-27b:free",
            ),
            "mistral" to ProviderInfo(
                "Mistral",
                "https://api.mistral.ai/v1/chat/completions",
                "mistral-small-latest",
            ),
        )

        /** Models offered in the AI settings screen (verify before editing). */
        val AVAILABLE_MODELS = listOf(
            "gemini-3.5-flash",
            "gemini-3.6-flash",
            "gemini-3.8-flash",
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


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
            val apiKey = prefs.geminiApiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
            if (apiKey.isBlank()) throw IllegalStateException("Falta la API key de Gemini: pégala en el inicio de sesión")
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

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw RuntimeException("Gemini ${response.code}: $raw")
                }
                extractText(raw)
            }
        }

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

package com.kai.app.data.ai

import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.coroutines.resumeWithException

/** Retry only explicit transient HTTP failures, never authentication or quota errors. */
class AiTransport(
    private val client: OkHttpClient,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    suspend fun execute(request: Request): Response {
        repeat(3) { attempt ->
            val response = once(request)
            if (response.code !in setOf(502, 503, 504, 529) || attempt == 2) return response
            val header = response.header("Retry-After")
            val delayMs = header?.toLongOrNull()?.times(1000)
                ?: header?.let { runCatching {
                    (ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(0)
                }.getOrNull() }
                ?: (1000L * (attempt + 1))
            // Respect a provider requesting a longer wait; do not hammer it early.
            if (delayMs !in 0..10_000) return response
            response.close()
            pause(delayMs)
        }
        error("Reintentos agotados")
    }
    private suspend fun once(request: Request): Response = suspendCancellableCoroutine { continuation ->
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
}

class AiHttpException(val provider: String, val status: Int) : IOException("$provider HTTP $status")

object AiErrors {
    fun chatText(text: String): String {
        val match = Regex("^Hubo un error:\\s*(Gemini|OpenRouter|Anthropic|NVIDIA|OpenAI|Mistral)\\s+(\\d{3})\\b", RegexOption.IGNORE_CASE).find(text)
            ?: return text
        return describe(AiHttpException(match.groupValues[1], match.groupValues[2].toInt()))
    }

    fun describe(error: Throwable): String = when (error) {
        is ProviderMismatchException -> "Esta clave parece ser de ${GeminiService.PROVIDERS.getValue(error.expected).label}. Selecciona ese proveedor en Ajustes antes de probarla. No se envió la clave."
        is AiHttpException -> when (error.status) {
            401 -> "${error.provider} rechazó la autenticación (401). Revisa la clave de ese proveedor en Ajustes."
            403 -> "${error.provider} denegó el acceso (403). Revisa permisos de la clave, región y acceso al modelo."
            404 -> "Modelo o endpoint no disponible en ${error.provider} (404). Revisa el modelo y la URL en Ajustes."
            402 -> "${error.provider} requiere saldo o facturación habilitada (402)."
            429 -> "Límite de uso o cuota de ${error.provider} (429). Espera o revisa el saldo y los límites de tu cuenta."
            502, 503, 504, 529 -> "${error.provider} no está disponible temporalmente (HTTP ${error.status}). Vuelve a intentarlo más tarde o cambia de modelo. Este código no indica una clave incorrecta."
            400, 422 -> "${error.provider} rechazó la solicitud (${error.status}). Revisa el modelo, el endpoint y su compatibilidad."
            in 300..399 -> "${error.provider} devolvió una redirección (${error.status}). Usa el endpoint HTTPS final en Ajustes."
            else -> "${error.provider} devolvió HTTP ${error.status}. Revisa su estado o la configuración en Ajustes."
        }
        is java.net.SocketTimeoutException -> "El proveedor tardó demasiado en responder. Intenta de nuevo."
        is java.net.UnknownHostException, is java.net.ConnectException -> "No pude conectar con el proveedor. Revisa tu conexión y el endpoint."
        is javax.net.ssl.SSLException -> "No pude establecer una conexión HTTPS segura con el proveedor."
        else -> if (error.message?.contains("Falta la API key", true) == true) "Falta la API key del proveedor seleccionado. Configúrala en Ajustes."
            else if (error is IllegalArgumentException) "Revisa la clave, el modelo y el endpoint HTTPS en Ajustes. No pegues comandos ni encabezados completos."
            else "El proveedor no devolvió una respuesta utilizable. Revisa el modelo en Ajustes o prueba la conexión."
    }
}

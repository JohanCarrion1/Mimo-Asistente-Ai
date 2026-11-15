package com.kai.app.data.ai

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class AiTransportTest {
    @Test fun unavailableServiceRetriesAndRecoversWithoutChangingCredentials() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(503))
            server.enqueue(MockResponse().setResponseCode(503).addHeader("Retry-After", "2"))
            server.enqueue(MockResponse().setBody("OK"))
            val delays = mutableListOf<Long>()
            val transport = AiTransport(OkHttpClient()) { delays.add(it) }
            val request = Request.Builder().url(server.url("/chat")).header("Authorization", "Bearer dummy").build()
            transport.execute(request).use { assertEquals(200, it.code) }
            assertEquals(listOf(1000L, 2000L), delays)
            repeat(3) { assertEquals("Bearer dummy", server.takeRequest().getHeader("Authorization")) }
        }
    }
    @Test fun retriesStopAtThreeAttempts() = runBlocking {
        MockWebServer().use { server ->
            repeat(3) { server.enqueue(MockResponse().setResponseCode(503)) }
            AiTransport(OkHttpClient()) {}.execute(Request.Builder().url(server.url("/")).build()).use { assertEquals(503, it.code) }
            assertEquals(3, server.requestCount)
        }
    }
    @Test fun longRetryAfterIsRespectedAndAuthQuotaErrorsAreNotRetried() = runBlocking {
        for (status in listOf(401, 403, 429, 503)) {
            MockWebServer().use { server ->
                server.enqueue(MockResponse().setResponseCode(status).addHeader("Retry-After", "60"))
                AiTransport(OkHttpClient()) { fail("No debe reintentar este caso") }
                    .execute(Request.Builder().url(server.url("/")).build()).use { assertEquals(status, it.code) }
                assertEquals(1, server.requestCount)
            }
        }
    }
    @Test fun providerOutageIsNotMisreportedAsAnInvalidKey() {
        val message = AiErrors.describe(AiHttpException("OpenRouter", 503))
        assertTrue(message.contains("503"))
        assertTrue(message.contains("temporalmente"))
        assertFalse(message.contains("clave no es válida"))
        assertTrue(AiErrors.describe(AiHttpException("Gemini", 401)).contains("autenticación"))
    }
}

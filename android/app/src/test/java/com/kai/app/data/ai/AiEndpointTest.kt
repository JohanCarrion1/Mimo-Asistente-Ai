package com.kai.app.data.ai

import org.junit.Assert.*
import org.junit.Test

class AiEndpointTest {
    @Test fun baseUrlsBecomeGenerationEndpointsWithoutDuplicatingPaths() {
        assertEquals("https://integrate.api.nvidia.com/v1/chat/completions", AiEndpoint.normalize("nvidia", "https://integrate.api.nvidia.com/v1/", "m"))
        assertEquals("https://api.anthropic.com/v1/messages", AiEndpoint.normalize("anthropic", "https://api.anthropic.com/v1", "m"))
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent", AiEndpoint.normalize("gemini", "https://generativelanguage.googleapis.com", "gemini-flash-latest"))
        val full = "https://openrouter.ai/api/v1/chat/completions"
        assertEquals(full, AiEndpoint.normalize("openrouter", full, "openrouter/free"))
    }
    @Test fun copiedBearerHeadersAndQuotesDoNotDuplicateAuthentication() {
        assertEquals("dummy-key", AiEndpoint.key("  \"Bearer dummy-key\"  "))
        assertEquals("dummy-key", AiEndpoint.key("'dummy-key'"))
    }
    @Test fun credentialsAndInsecureUrlsAreRejected() {
        for (url in listOf("http://example.com/v1", "https://user:pass@example.com", "https://example.com/#fragment")) {
            try { AiEndpoint.normalize("custom", url, "model"); fail("Endpoint inseguro") }
            catch (_: IllegalArgumentException) { }
        }
    }
    @Test fun legacyErrorsAreRenderedWithoutRawJsonOrCredentials() {
        val text = AiErrors.chatText("Hubo un error: Gemini 503: {\"error\":{\"code\":503,\"message\":\"private-data\"}}")
        assertTrue(text.contains("503"))
        assertFalse(text.contains("private-data"))
        assertFalse(text.contains("{"))
        assertEquals("Una respuesta normal", AiErrors.chatText("Una respuesta normal"))
    }
}

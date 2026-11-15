package com.kai.app.data.ai

import android.app.Application
import com.google.gson.JsonParser
import com.kai.app.data.prefs.KaiPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class ProviderRoutingTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    @Before fun reset() { app.getSharedPreferences("kai_prefs", 0).edit().clear().commit() }
    private fun client(check: (Request) -> Unit, json: String) = OkHttpClient.Builder().addInterceptor { chain ->
        check(chain.request())
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(json.toResponseBody("application/json".toMediaType())).build()
    }.build()

    @Test fun nvidiaKeyUnderGeminiIsBlockedBeforeAnyNetworkCall() = runBlocking {
        val prefs = KaiPreferences(app)
        prefs.aiProvider = "gemini"
        prefs.geminiApiKey = "nvapi-fake-not-a-real-key"
        var requests = 0
        try {
            GeminiService(prefs, client({ requests++ }, "{}")).askKai("hi")
            fail("Una clave NVIDIA no debe enviarse a Gemini")
        } catch (e: ProviderMismatchException) { assertEquals("nvidia", e.expected) }
        assertEquals(0, requests)
    }
    @Test fun nvidiaUsesItsOwnEndpointBearerHeaderAndModel() = runBlocking {
        val prefs = KaiPreferences(app)
        prefs.aiProvider = "nvidia"
        prefs.geminiApiKey = "nvapi-fake-not-a-real-key"
        prefs.providerModel = "nvidia/test-model"
        val http = client({ request ->
            assertEquals("integrate.api.nvidia.com", request.url.host)
            assertEquals("/v1/chat/completions", request.url.encodedPath)
            assertEquals("Bearer nvapi-fake-not-a-real-key", request.header("Authorization"))
            assertNull(request.header("x-goog-api-key"))
            val buffer = Buffer(); request.body!!.writeTo(buffer)
            assertEquals("nvidia/test-model", JsonParser.parseString(buffer.readUtf8()).asJsonObject.get("model").asString)
        }, """{"choices":[{"message":{"content":"OK"}}]}""")
        assertEquals("OK", GeminiService(prefs, http).askKai("hi"))
    }
    @Test fun customAnthropicFormatUsesMessagesAndApiKeyHeaders() = runBlocking {
        val prefs = KaiPreferences(app)
        prefs.aiProvider = "custom"
        prefs.aiProtocol = "anthropic"
        prefs.geminiApiKey = "sk-ant-fake-not-real"
        prefs.providerModel = "custom-model"
        prefs.providerEndpoint = "https://custom.example/v1"
        val http = client({ request ->
            assertEquals("custom.example", request.url.host)
            assertEquals("/v1/messages", request.url.encodedPath)
            assertEquals("sk-ant-fake-not-real", request.header("x-api-key"))
            assertNull(request.header("Authorization"))
            val buffer = Buffer(); request.body!!.writeTo(buffer)
            val body = JsonParser.parseString(buffer.readUtf8()).asJsonObject
            assertTrue(body.has("system"))
            assertFalse(body.getAsJsonArray("messages")[0].asJsonObject.get("role").asString == "system")
        }, """{"content":[{"type":"text","text":"OK"}]}""")
        assertEquals("OK", GeminiService(prefs, http).askKai("hi"))
    }
    @Test fun customGeminiFormatUsesGenerateContent() = runBlocking {
        val prefs = KaiPreferences(app)
        prefs.aiProvider = "custom"
        prefs.aiProtocol = "gemini"
        prefs.geminiApiKey = "AIza-fake-not-real"
        prefs.providerModel = "test-model"
        prefs.providerEndpoint = "https://custom.example/v1beta"
        val http = client({ request ->
            assertEquals("custom.example", request.url.host)
            assertEquals("/v1beta/models/test-model:generateContent", request.url.encodedPath)
            assertEquals("AIza-fake-not-real", request.header("x-goog-api-key"))
            val buffer = Buffer(); request.body!!.writeTo(buffer)
            assertTrue(JsonParser.parseString(buffer.readUtf8()).asJsonObject.has("contents"))
        }, """{"candidates":[{"content":{"parts":[{"text":"OK"}]}}]}""")
        assertEquals("OK", GeminiService(prefs, http).askKai("hi"))
    }
    @Test fun customGoogleDestinationCannotReceiveRecognizedNvidiaKey() {
        try {
            AiProviderRouting.validate("custom", "nvapi-fake", "https://generativelanguage.googleapis.com/v1beta", "openai")
            fail("No debe enviarse a Google")
        } catch (e: ProviderMismatchException) { assertEquals("nvidia", e.expected) }
    }
}

package com.kai.app.data.auth

import android.app.Application
import com.kai.app.data.prefs.KaiPreferences
import com.kai.app.data.ai.GeminiService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class AiConfigurationTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()
    @Before fun reset() { context.getSharedPreferences("kai_prefs", 0).edit().clear().commit() }

    @Test fun providerSettingsSurviveRestartAndRemainSeparate() {
        val prefs = KaiPreferences(context)
        prefs.aiProvider = "anthropic"
        prefs.geminiApiKey = "anthropic-test-key"
        prefs.providerModel = "selected-model"
        prefs.providerEndpoint = "https://api.anthropic.com/v1/messages"
        prefs.aiProvider = "nvidia"
        assertEquals("", prefs.geminiApiKey)
        assertEquals("", prefs.providerModel)
        prefs.geminiApiKey = "nvidia-test-key"
        val reopened = KaiPreferences(context)
        reopened.aiProvider = "anthropic"
        assertEquals("anthropic-test-key", reopened.geminiApiKey)
        assertEquals("selected-model", reopened.providerModel)
        assertEquals("https://api.anthropic.com/v1/messages", reopened.providerEndpoint)
        reopened.aiProvider = "nvidia"
        assertEquals("nvidia-test-key", reopened.geminiApiKey)
    }

    @Test fun insecureEndpointsAreRejectedBeforeAnyRequest() = runBlocking {
        val prefs = KaiPreferences(context)
        prefs.aiProvider = "custom"
        prefs.geminiApiKey = "test-key-never-send"
        prefs.providerModel = "test-model"
        for (endpoint in listOf("http://example.com/v1", "https://user:pass@example.com/v1", "https://example.com/v1#fragment")) {
            prefs.providerEndpoint = endpoint
            try {
                GeminiService(prefs).askKai("hello")
                fail("Un endpoint inseguro no debe recibir la clave")
            } catch (_: IllegalArgumentException) { }
        }
    }

    @Test fun screenAgentIsOptInAndCanBeDisabledPersistently() {
        val prefs = KaiPreferences(context)
        assertFalse(prefs.screenAgentEnabled)
        prefs.screenAgentEnabled = true
        assertTrue(KaiPreferences(context).screenAgentEnabled)
        prefs.screenAgentEnabled = false
        assertFalse(KaiPreferences(context).screenAgentEnabled)
    }
}

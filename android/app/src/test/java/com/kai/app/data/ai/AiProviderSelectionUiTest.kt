package com.kai.app.data.ai

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.kai.app.data.prefs.KaiPreferences
import com.kai.app.ui.components.AiConfiguration
import com.kai.app.ui.theme.KaiTheme
import com.kai.app.data.prefs.ThemeMode
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiProviderSelectionUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun pastedNvidiaKeyOffersAVisibleSwitchAndPreservesTheKey() {
        val app: Application = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("kai_prefs", 0).edit().clear().commit()
        val prefs = KaiPreferences(app)
        prefs.aiProvider = "gemini"
        compose.setContent {
            KaiTheme(themeMode = ThemeMode.DARK) {
                Surface { Column(Modifier.verticalScroll(rememberScrollState())) { AiConfiguration(prefs) } }
            }
        }
        compose.onNodeWithText("NVIDIA").assertExists()
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("nvapi-fake-not-real")
        compose.onNodeWithText("Usar NVIDIA con esta clave").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("nvidia", prefs.aiProvider)
        assertEquals("nvapi-fake-not-real", prefs.geminiApiKey)
        assertEquals("openai", prefs.aiProtocol)
        compose.onNodeWithText("Proveedor activo: NVIDIA").assertExists()
        compose.onNodeWithText("Destino de la solicitud: integrate.api.nvidia.com/v1/chat/completions").assertExists()
    }
}

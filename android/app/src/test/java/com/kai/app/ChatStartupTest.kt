package com.kai.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.kai.app.data.model.ChatRole
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = KaiApplication::class, sdk = [28])
class ChatStartupTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private val prepare = object : ExternalResource() {
        override fun before() {
            val app = RuntimeEnvironment.getApplication() as KaiApplication
            app.container.prefs.bubbleEnabled = false
            val prefs = app.container.prefs
            prefs.saveVerifiedAiProfile(prefs.aiProfile().copy(key = "test-key"))
            prefs.onboardingDone = true
            runBlocking {
                val id = app.container.conversationRepository.newConversation()
                app.container.prefs.lastConversationId = id
                app.container.conversationRepository.addMessage(id, ChatRole.USER, "Conversación guardada")
                app.container.conversationRepository.addMessage(id, ChatRole.KAI, "Respuesta guardada")
            }
        }
    }
    @get:Rule val rules: TestRule = RuleChain.outerRule(prepare).around(compose)

    @Test fun opensRestoredChatAndCanComposeAnotherMessage() {
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Conversación guardada").fetchSemanticsNodes().isNotEmpty()
        }
        // The drawer also contains the conversation title, even when closed.
        val message = hasText("Conversación guardada") and !hasClickAction()
        compose.onNode(message).performScrollTo()
        compose.onNode(message).assertIsDisplayed()
        compose.onNodeWithText("Organizar mi día").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("Mensaje nuevo")
        compose.onNodeWithContentDescription("Enviar").performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Mensaje nuevo").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Explorar una app").assertDoesNotExist()
    }
}

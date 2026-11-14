package com.kai.app.data.auth

import android.app.Application
import com.kai.app.data.prefs.KaiPreferences
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class SessionRestorationTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()

    @Before fun reset() {
        context.getSharedPreferences("kai_prefs", 0).edit().clear().commit()
    }

    private fun reopen(): RestoredSession {
        val reloaded = KaiPreferences(context)
        return SessionRestoration.resolve(null, reloaded.isGuestSession, reloaded.onboardingDone)
    }

    @Test fun guestReopensInChatWithoutFirebase() {
        KaiPreferences(context).apply {
            rememberGuestSession()
            lastConversationId = 42L
            geminiApiKey = "saved-key"
        }
        repeat(3) {
            assertEquals(AuthDestination.CHAT, reopen().destination)
            assertEquals(SessionRestoration.GUEST_EMAIL, reopen().userId)
            assertEquals(42L, KaiPreferences(context).lastConversationId)
            assertEquals("saved-key", KaiPreferences(context).geminiApiKey)
        }
    }

    @Test fun legacyGuestSessionIsRestoredOnUpgrade() {
        val prefs = context.getSharedPreferences("kai_prefs", 0)
        prefs.edit().putString("kai_last_user", SessionRestoration.GUEST_EMAIL)
            .putBoolean("kai_onboarding_done", true).commit()
        assertEquals(AuthDestination.CHAT, reopen().destination)
    }

    @Test fun explicitSignOutIsRememberedAfterRestart() {
        KaiPreferences(context).rememberGuestSession()
        KaiPreferences(context).clearSession()
        assertEquals(AuthDestination.SPLASH, reopen().destination)
        assertNull(reopen().userId)
    }

    @Test fun savedRealEmailDoesNotReplaceFirebaseAuthentication() {
        KaiPreferences(context).rememberAuthenticatedUser("user@example.com")
        assertEquals(AuthDestination.SPLASH, reopen().destination)
        assertEquals(AuthDestination.CHAT, SessionRestoration.resolve("user@example.com", false, true).destination)
    }

    @Test fun welcomeIsOnlyNeededBeforeOnboarding() {
        assertEquals(AuthDestination.WELCOME, SessionRestoration.resolve("uid", false, false).destination)
        assertEquals(AuthDestination.CHAT, SessionRestoration.resolve("uid", false, true).destination)
        assertEquals(AuthDestination.SPLASH, SessionRestoration.resolve(null, false, false).destination)
    }
}

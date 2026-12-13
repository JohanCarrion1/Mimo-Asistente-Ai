package com.kai.app.voice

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
class WakePreferencesTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    @Before fun reset() { app.getSharedPreferences("kai_prefs", 0).edit().clear().commit() }
    @Test fun upgradeDoesNotEnablePermanentOverlayOrMicrophone() {
        app.getSharedPreferences("kai_prefs", 0).edit().putBoolean("bubble_always_visible_opt_in_v2", true).commit()
        val prefs = KaiPreferences(app)
        assertFalse(prefs.wakeWordEnabled)
        assertFalse(prefs.allowSystemWakeRecognition)
        assertFalse(WakeWordService.supported(app))
    }
    @Test fun explicitChoicesPersist() {
        val prefs = KaiPreferences(app)
        prefs.wakeWordEnabled = true
        prefs.allowSystemWakeRecognition = true
        assertTrue(KaiPreferences(app).wakeWordEnabled)
        assertTrue(KaiPreferences(app).allowSystemWakeRecognition)
    }
}

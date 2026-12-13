package com.kai.app.voice

import android.Manifest
import android.content.Intent
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.kai.app.KaiApplication
import com.kai.app.ui.overlay.FloatingBubbleService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowSpeechRecognizer
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(application = KaiApplication::class, sdk = [28], qualifiers = "es-rPE")
class WakeWordLocaleTest {
    @Test
    @Suppress("DEPRECATION")
    fun retriesSpanishAfterAnUnsupportedLocaleAndOpensThePanelOnMimo() {
        val app = RuntimeEnvironment.getApplication() as KaiApplication
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val speechService = ResolveInfo().apply {
            serviceInfo = ServiceInfo().apply {
                packageName = "com.example.speech"
                name = "com.example.speech.Recognizer"
            }
        }
        shadowOf(app.packageManager).addResolveInfoForIntent(Intent(RecognitionService.SERVICE_INTERFACE), speechService)
        app.container.prefs.apply {
            wakeWordEnabled = true
            allowSystemWakeRecognition = true
            ttsLanguage = "en-US"
        }

        val overlay = Robolectric.buildService(FloatingBubbleService::class.java).create()
        val wake = Robolectric.buildService(WakeWordService::class.java).create()
        val looper = shadowOf(Looper.getMainLooper())
        try {
            overlay.startCommand(0, 1)
            wake.startCommand(0, 1)
            looper.idle()
            val first = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
            assertEquals("es-PE", first.lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
            first.triggerOnError(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED)
            looper.idleFor(Duration.ofMillis(500))

            val second = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
            val tag = second.lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)
            assertTrue(tag.orEmpty().startsWith("es-"))
            assertNotEquals("es-PE", tag)
            second.triggerOnReadyForSpeech(Bundle())
            second.triggerOnResults(Bundle().apply {
                putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("Mimo"))
            })
            looper.idle()
            assertEquals(tag, app.container.prefs.systemWakeLanguage)
            assertEquals("Dime qué necesitas…", WakeWordService.status.value)
        } finally {
            wake.destroy()
            overlay.destroy()
            ShadowSettings.setCanDrawOverlays(false)
            looper.idle()
        }
    }
}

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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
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
    @Suppress("DEPRECATION")
    private fun withListening(test: (WakeWordService) -> Unit) {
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
            allowSystemWakeRecognition = true
            ttsLanguage = "en-US"
        }

        WakeWordService.start(app)
        val overlay = Robolectric.buildService(FloatingBubbleService::class.java).create()
        val wake = Robolectric.buildService(WakeWordService::class.java).create()
        val looper = shadowOf(Looper.getMainLooper())
        try {
            overlay.startCommand(0, 1)
            wake.startCommand(0, 1)
            looper.idle()
            assertTrue(WakeWordService.status.value, WakeWordService.listening.value)
            test(wake.get())
        } finally {
            WakeWordService.stop(app)
            wake.destroy()
            overlay.destroy()
            ShadowSettings.setCanDrawOverlays(false)
            looper.idle()
        }
    }

    @Test
    fun retriesSpanishAndAcceptsTheWakePhraseFromAnAlternative() = withListening {
        val looper = shadowOf(Looper.getMainLooper())
        val first = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        assertEquals("es-PE", first.lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        first.triggerOnError(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED)
        looper.idleFor(Duration.ofMillis(500))

        val second = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        val tag = second.lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)
        assertTrue(tag.orEmpty().startsWith("es-"))
        assertNotEquals("es-PE", tag)
        second.triggerOnReadyForSpeech(Bundle())
        second.triggerOnResults(results("mínimo", "Mimo"))
        assertEquals("Dime qué necesitas…", WakeWordService.status.value)
        assertEquals(tag, (RuntimeEnvironment.getApplication() as KaiApplication).container.prefs.systemWakeLanguage)
        looper.idleFor(Duration.ofMillis(500))
        second.triggerOnResults(results("qué hora es"))
        assertTrue(second.isDestroyed)
        assertFalse(WakeWordService.listening.value)
        assertEquals("Orden enviada. Micrófono apagado.", WakeWordService.status.value)
    }

    @Test
    fun silenceClosesTheMicrophoneAndCancelsRetries() = withListening {
        val looper = shadowOf(Looper.getMainLooper())
        val recognizer = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        val shadow = shadowOf(recognizer)
        shadow.triggerOnReadyForSpeech(Bundle())
        looper.idleFor(Duration.ofSeconds(31))
        assertFalse(WakeWordService.listening.value)
        assertTrue(shadow.isDestroyed)
        looper.idleFor(Duration.ofSeconds(20))
        assertSame(recognizer, ShadowSpeechRecognizer.getLatestSpeechRecognizer())
    }

    @Test
    fun stoppingFromTheNotificationDiscardsLateCommands() = withListening { service ->
        val recognizer = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        recognizer.triggerOnReadyForSpeech(Bundle())
        assertTrue(shadowOf(service).lastForegroundNotification.actions.isNotEmpty())
        shadowOf(service).lastForegroundNotification.actions.single().actionIntent.send()
        val app = RuntimeEnvironment.getApplication()
        val stopIntent = generateSequence { shadowOf(app).nextStartedService }
            .first { it.action == "com.kai.app.STOP_WAKE" }
        service.onStartCommand(stopIntent, 0, 2)
        recognizer.triggerOnResults(results("Mimo, qué hora es"))
        assertTrue(recognizer.isDestroyed)
        assertFalse(WakeWordService.listening.value)
        assertEquals("Escucha detenida. Micrófono apagado.", WakeWordService.status.value)
    }

    private fun results(vararg texts: String) = Bundle().apply {
        putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(*texts))
    }
}

package com.kai.app.voice

import android.app.Application
import android.content.Intent
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSpeechRecognizer

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class SpeechDictationTest {
    @Test fun sendsExactlyOnceAfterFinalRecognitionAndIgnoresCancelledRecognition() {
        val app = RuntimeEnvironment.getApplication()
        val service = ResolveInfo().apply {
            serviceInfo = ServiceInfo().apply {
                packageName = "com.example.speech"
                name = "com.example.speech.Recognizer"
            }
        }
        shadowOf(app.packageManager).addResolveInfoForIntent(Intent(RecognitionService.SERVICE_INTERFACE), service)
        val dictation = SpeechDictation(app)
        val messages = mutableListOf<String>()
        val errors = mutableListOf<String>()

        dictation.toggle("es-ES", { messages.add(it) }, { errors.add(it) })
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(dictation.isListening.value)
        val first = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        first.triggerOnPartialResults(result("Abre"))
        first.triggerOnEndOfSpeech()
        assertTrue(messages.isEmpty())
        first.triggerOnResults(result("Abre la música"))
        first.triggerOnResults(result("Resultado duplicado"))
        assertEquals(listOf("Abre la música"), messages)
        assertFalse(dictation.isListening.value)

        dictation.toggle("es-ES", { messages.add(it) }, { errors.add(it) })
        shadowOf(Looper.getMainLooper()).idle()
        val cancelled = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        dictation.cancel()
        cancelled.triggerOnResults(result("Resultado atrasado"))
        assertEquals(listOf("Abre la música"), messages)
        assertTrue(errors.isEmpty())
    }

    private fun result(text: String) = Bundle().apply {
        putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text))
    }
}

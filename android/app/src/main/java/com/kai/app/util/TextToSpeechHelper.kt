package com.kai.app.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import com.kai.app.data.prefs.KaiPreferences
import java.util.Locale

/**
 * Wraps the platform TextToSpeech engine. "Respuesta sonora" makes Kai read its
 * replies aloud using the language/pitch configured in Settings.
 */
class TextToSpeechHelper(
    context: Context,
    private val prefs: KaiPreferences,
) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    val isSpeaking: Boolean get() = tts?.isSpeaking == true
    private var ready = false
    private var pending: String? = null

    private val initListener = TextToSpeech.OnInitListener { status ->
        if (status == TextToSpeech.SUCCESS) {
            ready = true
            applyPrefs()
            pending?.let { speak(it) }
            pending = null
        }
    }

    init {
        runCatching { tts = TextToSpeech(appContext, initListener) }
    }

    /** Applies language, pitch and speech rate from the stored preferences. */
    fun applyPrefs() {
        val engine = tts ?: return
        val tag = prefs.ttsLanguage ?: Locale.getDefault().toLanguageTag()
        val locale = Locale.forLanguageTag(tag)
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            runCatching { engine.setLanguage(Locale.getDefault()) }
        }
        engine.setPitch(prefs.ttsPitch)
        engine.setSpeechRate(if (prefs.fullVoiceResponses) 1.0f else 1.06f)
    }

    /** Speaks [text] aloud. Called only when "Respuesta sonora" is on. */
    fun speak(text: String) {
        val engine = tts ?: return
        if (!ready) {
            pending = text
            return
        }
        applyPrefs()
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kai_${System.nanoTime()}")
        if (result == TextToSpeech.ERROR) playChime()
    }

    /** Short "acknowledgment" sound, used when responses are not spoken in full. */
    fun playChime() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tone.startTone(ToneGenerator.TONE_PROP_ACK, 180)
            tone.release()
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        ready = false
        tts = null
    }

    /** Installed TTS languages, labelled with their display name. */
    fun availableLanguages(): List<Pair<String, String>> =
        (tts?.availableLanguages ?: emptySet())
            .map { locale -> locale.toLanguageTag() to locale.getDisplayName(Locale.getDefault()) }
            .sortedBy { it.second }
}

package com.kai.app.voice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Owns a single microphone session and delivers its final transcript at most once. */
class SpeechDictation(private val context: Context, private val keepWakePanel: Boolean = false) {
    private val handler = Handler(Looper.getMainLooper())
    private val listening = MutableStateFlow(false)
    val isListening = listening.asStateFlow()
    private var recognizer: SpeechRecognizer? = null
    private var completionTimeout: Runnable? = null
    private var sessionTimeout: Runnable? = null
    private var pendingStart: Runnable? = null
    private var screenReceiverRegistered = false
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) cancel()
        }
    }

    fun toggle(language: String?, onText: (String) -> Unit, onError: (String) -> Unit) {
        val active = recognizer
        if (active != null) {
            if (pendingStart != null) {
                cancel()
                return
            }
            runCatching {
                active.stopListening()
                waitForFinal(active, onError)
            }.onFailure {
                close(active, cancel = true)
                onError("No se pudo terminar el dictado.")
            }
            return
        }

        val systemAvailable = WakeWordService.systemAvailable(context)
        val useLocal = !systemAvailable && WakeWordService.localAvailable(context)
        if (!systemAvailable && !useLocal) {
            onError("El reconocimiento de voz no está disponible en este teléfono.")
            return
        }
        val session = runCatching {
            if (useLocal && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context)
        }.getOrElse {
            onError("No se pudo iniciar el micrófono.")
            return
        }

        val wakeWasListening = WakeWordService.listening.value
        WakeWordService.stop(context, keepPanel = keepWakePanel)
        recognizer = session
        listening.value = true
        fun finishWithError(message: String) {
            if (recognizer !== session) return
            close(session, cancel = true)
            onError(message)
        }

        val listener = object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                if (recognizer !== session) return
                val text = results.transcript()
                close(session, cancel = false)
                if (text.isEmpty()) onError("No te escuché. Inténtalo de nuevo.")
                else onText(text)
            }

            override fun onError(error: Int) {
                finishWithError(when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No te escuché. Inténtalo de nuevo."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El micrófono está ocupado. Inténtalo de nuevo."
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        "El idioma de dictado no está disponible en el motor de voz."
                    else -> "No se pudo completar el dictado."
                })
            }

            override fun onEndOfSpeech() {
                if (recognizer === session) waitForFinal(session, onError)
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }
        runCatching {
            context.registerScreenOffReceiver(screenOff)
            screenReceiverRegistered = true
            session.setRecognitionListener(listener)
            sessionTimeout = Runnable { finishWithError("Terminó el tiempo del dictado. Micrófono apagado.") }.also {
                handler.postDelayed(it, 30_000)
            }
            val start = Runnable {
                pendingStart = null
                if (recognizer === session) {
                    runCatching { session.startListening(speechIntent(language, useLocal, partial = false)) }
                        .onFailure { finishWithError("No se pudo iniciar el micrófono.") }
                }
            }
            if (wakeWasListening) {
                pendingStart = start
                handler.postDelayed(start, 250)
            } else {
                start.run()
            }
        }.onFailure { finishWithError("No se pudo iniciar el micrófono.") }
    }

    fun cancel() {
        recognizer?.let { close(it, cancel = true) }
    }

    private fun waitForFinal(session: SpeechRecognizer, onError: (String) -> Unit) {
        completionTimeout?.let(handler::removeCallbacks)
        completionTimeout = Runnable {
            if (recognizer === session) {
                close(session, cancel = true)
                onError("El motor no terminó el dictado. Micrófono apagado.")
            }
        }.also { handler.postDelayed(it, 6_000) }
    }

    private fun close(session: SpeechRecognizer, cancel: Boolean) {
        recognizer = null
        completionTimeout?.let(handler::removeCallbacks)
        completionTimeout = null
        sessionTimeout?.let(handler::removeCallbacks)
        sessionTimeout = null
        pendingStart?.let(handler::removeCallbacks)
        pendingStart = null
        if (screenReceiverRegistered) {
            context.unregisterReceiver(screenOff)
            screenReceiverRegistered = false
        }
        listening.value = false
        if (cancel) runCatching { session.cancel() }
        runCatching { session.destroy() }
    }
}

internal fun Bundle?.transcript(): String = this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
    ?.firstOrNull()?.trim().orEmpty()

internal fun speechIntent(language: String?, local: Boolean, partial: Boolean): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        language?.let { putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, partial)
        if (!partial) putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 850L)
        if (local) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
    }


internal fun Context.registerScreenOffReceiver(receiver: BroadcastReceiver) {
    val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
    if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
    else registerReceiver(receiver, filter)
}

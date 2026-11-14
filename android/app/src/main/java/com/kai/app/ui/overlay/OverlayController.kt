package com.kai.app.ui.overlay

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.ActivityCompat
import com.kai.app.data.model.ChatRole
import com.kai.app.data.model.ChatTurn
import com.kai.app.kaiContainer
import com.kai.app.util.CommandResult
import com.kai.app.util.DeviceCommands
import com.kai.app.util.NativeActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * State holder for the floating bubble: messages, panel visibility, mic and
 * Gemini fallback. Lives in [FloatingBubbleService] (a foreground service), so
 * it is a plain class instead of an AndroidViewModel.
 */
class OverlayController(private val appContext: Context) {

    data class BubbleMsg(val fromUser: Boolean, val text: String)

    private val prefs = appContext.kaiContainer.prefs
    private val gemini = appContext.kaiContainer.geminiService

    private val _messages = MutableStateFlow<List<BubbleMsg>>(emptyList())
    val messages: StateFlow<List<BubbleMsg>> = _messages.asStateFlow()

    private val _isOpen = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var recognizer: SpeechRecognizer? = null

    val bubbleX: Float get() = prefs.bubbleX
    val bubbleY: Float get() = prefs.bubbleY

    fun setOpen(open: Boolean) {
        if (!open) stopListening()
        _isOpen.value = open
    }

    fun setInput(text: String) {
        _input.value = text
    }

    fun submit() {
        val text = _input.value.trim()
        if (text.isEmpty() || _isThinking.value) return
        _input.value = ""
        com.kai.app.voice.WakeWordService.pause()
        _messages.value = _messages.value + BubbleMsg(fromUser = true, text)
        scope.launch { run(text) }
    }

    private suspend fun run(text: String) {
        _isThinking.value = true
        try {
            if (prefs.screenAgentEnabled) {
                appendKai(appContext.kaiContainer.screenAgent.respond(text))
                return
            }
            when (val result = DeviceCommands.handle(text, appContext)) {
                is CommandResult.Reply -> appendKai(result.text)
                CommandResult.Screenshot -> appendKai("Tomando captura de pantalla…")
                CommandResult.Unhandled -> askGemini(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            appendKai(friendlyError(e))
        } finally {
            _isThinking.value = false
            com.kai.app.voice.WakeWordService.resume()
        }
    }

    private suspend fun askGemini(userText: String) {
        val history = _messages.value.takeLast(10)
            .map { ChatTurn(if (it.fromUser) ChatRole.USER else ChatRole.KAI, it.text) }
        try {
            appendKai(gemini.askKai(userText, history))
        } catch (e: Exception) {
            appendKai(friendlyError(e))
        }
    }

    private fun friendlyError(e: Exception): String {
        val d = e.message.orEmpty()
        return when {
            d.contains("Falta GEMINI_API_KEY") -> "Falta la clave de Gemini en android/local.properties."
            d.contains("API key", ignoreCase = true) -> "La clave de Gemini no es válida."
            d.contains("quota", ignoreCase = true) || d.contains("429") ->
                "Mimo está muy ocupado. Espera un momento e inténtalo de nuevo."
            d.contains("404") -> "El modelo de IA ya no está disponible."
            e is java.net.UnknownHostException || e is java.net.ConnectException ->
                "Hubo un error: revisa tu conexión a internet."
            e is java.net.SocketTimeoutException -> "Mimo tardó demasiado en responder. Intenta de nuevo."
            else -> "Hubo un error. Intenta de nuevo."
        }
    }

    private fun appendKai(text: String) {
        _messages.value = _messages.value + BubbleMsg(fromUser = false, text)
    }

    // --- Mic ---------------------------------------------------------------

    fun toggleMic() {
        com.kai.app.voice.WakeWordService.pause()
        if (_isListening.value) {
            stopListening()
        } else {
            startListening()
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            appendKai("El reconocimiento de voz no está disponible en este dispositivo.")
            com.kai.app.voice.WakeWordService.resume()
            return
        }
        if (ActivityCompat.checkSelfPermission(appContext, android.Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            appendKai("Necesitas el permiso de micrófono. Ábrelo en Ajustes de Mimo.")
            NativeActions.openAppPermissions(appContext)
            com.kai.app.voice.WakeWordService.resume()
            return
        }
        recognizer?.destroy()
        val sr = SpeechRecognizer.createSpeechRecognizer(appContext)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _isListening.value = false
            }

            override fun onError(error: Int) {
                stopListening()
            }

            override fun onResults(results: Bundle?) {
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { _input.value = it }
                stopListening()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.let { _input.value = it }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        sr.startListening(intent)
    }

    fun stopListening() {
        recognizer?.let {
            runCatching { it.stopListening() }
            runCatching { it.destroy() }
        }
        recognizer = null
        _isListening.value = false
        com.kai.app.voice.WakeWordService.resume()
    }

    // --- Position persistence ------------------------------------------------

    fun onDragFinished(normX: Float, normY: Float) {
        prefs.bubbleX = normX.coerceIn(0f, 1f)
        prefs.bubbleY = normY.coerceIn(0f, 1f)
    }

    fun destroy() {
        stopListening()
        scope.cancel()
    }
}

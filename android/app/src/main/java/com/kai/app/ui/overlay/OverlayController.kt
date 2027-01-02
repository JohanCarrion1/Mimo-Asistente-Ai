package com.kai.app.ui.overlay

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import com.kai.app.data.model.ChatRole
import com.kai.app.data.model.ChatTurn
import com.kai.app.kaiContainer
import com.kai.app.util.CommandResult
import com.kai.app.util.DeviceCommands
import com.kai.app.util.NativeActions
import com.kai.app.voice.SpeechDictation
import com.kai.app.voice.WakeWordService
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

    private val dictation = SpeechDictation(appContext, keepWakePanel = true)
    val isListening = dictation.isListening

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()
    private val _isControllingScreen = MutableStateFlow(false)
    val isControllingScreen = _isControllingScreen.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var wakePreview = false


    fun setOpen(open: Boolean) {
        if (!open) {
            dictation.cancel()
            if (wakePreview) {
                wakePreview = false
                _input.value = ""
                WakeWordService.cancelCommand()
            }
        }
        _isOpen.value = open
    }

    fun setInput(text: String) {
        _input.value = text
    }

    fun submit() {
        if (!isListening.value) submitText(_input.value, clearInput = true)
    }

    fun showWake(text: String, submit: Boolean): Boolean {
        if (_isThinking.value || isListening.value) return false
        if (!_isOpen.value) {
            wakePreview = true
            setOpen(true)
        }
        if (submit) {
            submitText(text, clearInput = wakePreview)
            wakePreview = false
        } else if (wakePreview) {
            _input.value = text
        }
        return true
    }

    fun dismissWakePreview() {
        if (!wakePreview) return
        wakePreview = false
        _input.value = ""
        setOpen(false)
    }

    private fun submitText(input: String, clearInput: Boolean) {
        val text = input.trim()
        if (text.isEmpty() || _isThinking.value) return
        if (clearInput) _input.value = ""
        _isThinking.value = true
        WakeWordService.pause(this)
        _messages.value = _messages.value + BubbleMsg(fromUser = true, text)
        scope.launch { run(text) }
    }

    private suspend fun run(text: String) {
        try {
            if (prefs.screenAgentEnabled) {
                appendKai(appContext.kaiContainer.screenAgent.respond(text, history()) { _isControllingScreen.value = it })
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
            WakeWordService.resume(this)
        }
    }

    private suspend fun askGemini(userText: String) {
        try {
            appendKai(gemini.askKai(userText, history()))
        } catch (e: Exception) {
            appendKai(friendlyError(e))
        }
    }

    private fun history(): List<ChatTurn> = _messages.value.dropLast(1).takeLast(10)
        .map { ChatTurn(if (it.fromUser) ChatRole.USER else ChatRole.KAI, it.text) }

    private fun friendlyError(e: Exception): String = com.kai.app.data.ai.AiErrors.describe(e)

    private fun appendKai(text: String) {
        _messages.value = _messages.value + BubbleMsg(fromUser = false, text)
    }

    fun toggleMic() {
        if (_isThinking.value) return
        if (ActivityCompat.checkSelfPermission(appContext, android.Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            appendKai("Concede a Mimo el permiso de micrófono en Ajustes.")
            NativeActions.openAppPermissions(appContext)
            return
        }
        dictation.toggle(prefs.systemWakeLanguage ?: prefs.localWakeLanguage, { submitText(it, clearInput = false) }, ::appendKai)
    }

    fun destroy() {
        dictation.cancel()
        scope.cancel()
        WakeWordService.resume(this)
    }
}

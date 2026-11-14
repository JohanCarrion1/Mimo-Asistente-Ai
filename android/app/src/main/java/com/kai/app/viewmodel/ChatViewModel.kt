package com.kai.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kai.app.data.local.ConversationEntity
import com.kai.app.data.model.ChatRole
import com.kai.app.data.model.ChatTurn
import com.kai.app.kaiContainer
import com.kai.app.util.Haptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Port of App.tsx::handleAskKai, extended with Room-backed history, Gemini
 * model/temperature settings and native feedback (haptics + notifications).
 */
class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val container = application.kaiContainer
    private val geminiService = container.geminiService
    private val repository = container.conversationRepository
    private val prefs = container.prefs
    private val notifications = container.notifications

    private val _messages = MutableStateFlow<List<ChatTurn>>(emptyList())
    val messages = _messages.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking = _isThinking.asStateFlow()

    private val _conversations = MutableStateFlow<List<ConversationEntity>>(emptyList())
    val conversations = _conversations.asStateFlow()

    private val conversationMutex = Mutex()
    private var conversationId = -1L
    private var messagesJob: Job? = null

    init {
        viewModelScope.launch {
            ensureConversation()

            repository.observeConversations().collect { _conversations.value = it }
        }
    }

    fun ask(text: String) {
        val message = text.trim()
        if (message.isEmpty() || _isThinking.value) return
        _isThinking.value = true
        if (prefs.hapticsEnabled) Haptics.tick(getApplication())

        viewModelScope.launch {
            try {
                val targetId = ensureConversation()
                repository.addMessage(targetId, ChatRole.USER, message)
                try {
                    val history = repository.history(targetId).dropLast(1)
                    val reply = geminiService.askKai(
                        message = message,
                        history = history,
                        model = prefs.aiModel,
                        temperature = prefs.aiTemperature,
                    )
                    repository.addMessage(targetId, ChatRole.KAI, reply)
                    speakReply(reply)
                    if (prefs.notificationsEnabled) notifications.notifyAiResponse(reply)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    repository.addMessage(targetId, ChatRole.KAI, errorMessage(e))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A storage failure must not leave the send button permanently disabled.
            } finally {
                _isThinking.value = false
            }
        }
    }

    /** Adds a Kai message directly (quick actions like time/battery/greeting). */
    fun systemReply(text: String) {
        viewModelScope.launch {
            try {
                val targetId = ensureConversation()
                repository.addMessage(targetId, ChatRole.KAI, text)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return@launch
            }
            speakReply(text)
            if (prefs.notificationsEnabled) notifications.notifyAiResponse(text)
        }
    }

    private fun speakReply(text: String) {
        if (!prefs.soundResponses) return
        container.tts.applyPrefs()
        if (prefs.fullVoiceResponses) {
            container.tts.speak(text)
        } else {
            container.tts.playChime()
        }
    }

    /** Human-readable message for the chat bubble, matching the reported issue. */
    private fun errorMessage(e: Exception): String {
        val detail = e.message ?: ""
        return when {
            e is java.net.UnknownHostException || e is java.net.ConnectException ->
                "Hubo un error: revisa tu conexión a internet."
            e is java.net.SocketTimeoutException ->
                "Mimo tardó demasiado en responder. Intenta de nuevo."
            detail.contains("Falta la API key", ignoreCase = true) ->
                "Falta la API key de la IA: pégala en el inicio de sesión."
            detail.contains("API key", ignoreCase = true) ->
                "Error: la API key no es válida. Revísala en el inicio de sesión."
            detail.contains("quota", ignoreCase = true) || detail.contains("429") ->
                "Mimo está muy ocupado (límite de uso). Espera un momento e inténtalo de nuevo."
            detail.contains("404") ->
                "Error: el modelo de IA ya no está disponible. Cámbialo en Ajustes."
            else -> "Hubo un error: ${detail.take(120)}"
        }
    }

    fun newConversation() {
        viewModelScope.launch {
            conversationMutex.withLock {
                activateConversation(repository.newConversation())
            }
        }
    }

    fun selectConversation(id: Long) {
        viewModelScope.launch {
            conversationMutex.withLock {
                activateConversation(repository.ensureConversation(id))
            }
        }
    }

    private suspend fun ensureConversation(): Long = conversationMutex.withLock {
        if (conversationId <= 0L) {
            activateConversation(repository.ensureConversation(prefs.lastConversationId))
        }
        conversationId
    }

    private fun activateConversation(id: Long) {
        conversationId = id
        prefs.lastConversationId = id
        _messages.value = emptyList()
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            repository.observeMessages(id).collect { _messages.value = it }
        }
    }
}

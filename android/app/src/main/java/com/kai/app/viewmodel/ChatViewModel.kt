package com.kai.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kai.app.data.local.ConversationEntity
import com.kai.app.data.model.ChatRole
import com.kai.app.data.model.ChatTurn
import com.kai.app.kaiContainer
import com.kai.app.util.Haptics
import com.kai.app.voice.WakeWordService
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
    private var currentTask: Job? = null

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
        WakeWordService.pause(this)
        if (prefs.hapticsEnabled) Haptics.tick(getApplication())

        currentTask = viewModelScope.launch {
            try {
                val targetId = ensureConversation()
                repository.addMessage(targetId, ChatRole.USER, message)
                try {
                    val history = repository.history(targetId).dropLast(1)
                    val reply = container.screenAgent.respond(message, history)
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
                WakeWordService.resume(this@ChatViewModel)
            }
        }
    }

    override fun onCleared() {
        WakeWordService.resume(this)
        super.onCleared()
    }

    fun stopTask() {
        currentTask?.cancel()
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
    private fun errorMessage(e: Exception): String = com.kai.app.data.ai.AiErrors.describe(e)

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

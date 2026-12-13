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
    private val ownerUid = container.authRepository.currentUser?.uid

    private val _messages = MutableStateFlow<List<ChatTurn>>(emptyList())
    val messages = _messages.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking = _isThinking.asStateFlow()

    private val _conversations = MutableStateFlow<List<ConversationEntity>>(emptyList())
    val conversations = _conversations.asStateFlow()

    private var conversationId = -1L
    private var messagesJob: Job? = null

    init {
        viewModelScope.launch {
            val uid = ownerUid ?: return@launch
            ensureConversation(uid)
            repository.observeConversations(uid).collect { _conversations.value = it }
        }
    }

    fun ask(text: String) {
        val uid = ownerUid ?: return
        if (text.isBlank() || conversationId <= 0L || _isThinking.value) return
        val target = conversationId
        _isThinking.value = true
        if (prefs.hapticsEnabled) Haptics.tick(getApplication())

        viewModelScope.launch {
            try {
                val history = repository.history(target)
                repository.addMessage(uid, target, ChatRole.USER, text)
                val reply = geminiService.askKai(
                    message = text,
                    history = history,
                    model = prefs.aiModel,
                    temperature = prefs.aiTemperature,
                )
                repository.addMessage(uid, target, ChatRole.KAI, reply)
                speakReply(reply)
                if (prefs.notificationsEnabled) notifications.notifyAiResponse(reply)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                try {
                    repository.addMessage(uid, target, ChatRole.KAI, errorMessage(e))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (writeError: Exception) {
                    android.util.Log.e("MimoChat", "No se pudo guardar la respuesta", writeError)
                }
            } finally {
                _isThinking.value = false
            }
        }
    }

    /** Adds a Kai message directly (quick actions like time/battery/greeting). */
    fun systemReply(text: String) {
        val uid = ownerUid ?: return
        val target = conversationId
        if (target <= 0L) return
        viewModelScope.launch {
            try {
                repository.addMessage(uid, target, ChatRole.KAI, text)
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
        val uid = ownerUid ?: return
        viewModelScope.launch {
            conversationId = repository.newConversation(uid)
            prefs.lastConversationId = conversationId
            _messages.value = emptyList()
            collectMessages()
        }
    }

    fun selectConversation(id: Long) {
        val uid = ownerUid ?: return
        viewModelScope.launch {
            conversationId = repository.ensureConversation(uid, id)
            prefs.lastConversationId = conversationId
            collectMessages()
        }
    }

    private suspend fun ensureConversation(uid: String) {
        if (conversationId <= 0L) {
            conversationId = repository.ensureConversation(uid, prefs.lastConversationId)
            prefs.lastConversationId = conversationId
            collectMessages()
        }
    }

    private fun collectMessages() {
        messagesJob?.cancel()
        val target = conversationId
        messagesJob = viewModelScope.launch {
            repository.observeMessages(target).collect { _messages.value = it }
        }
    }
}

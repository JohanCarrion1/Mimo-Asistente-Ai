package com.kai.app.data.local

import com.kai.app.data.model.ChatRole
import com.kai.app.data.model.ChatTurn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Persists the chat history in Room so conversations survive restarts, mirroring
 * the drawer's "Conversaciones" section of the web app.
 */
class ConversationRepository(private val dao: ChatDao) {

    fun observeConversations(): Flow<List<ConversationEntity>> = dao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<ChatTurn>> =
        dao.observeMessages(conversationId).map { list ->
            list.map { ChatTurn(it.role.toRole(), it.text) }
        }

    /** Returns [preferredId] when it still exists, otherwise creates a fresh one. */
    suspend fun ensureConversation(preferredId: Long): Long {
        if (preferredId > 0L && dao.conversation(preferredId) != null) return preferredId
        return dao.insertConversation(
            ConversationEntity(title = NEW_CONVERSATION_TITLE, createdAt = System.currentTimeMillis()),
        )
    }

    suspend fun newConversation(): Long = dao.insertConversation(
        ConversationEntity(title = NEW_CONVERSATION_TITLE, createdAt = System.currentTimeMillis()),
    )

    suspend fun addMessage(conversationId: Long, role: ChatRole, text: String) {
        dao.insertMessage(
            ChatMessageEntity(
                conversationId = conversationId,
                role = role.name.lowercase(),
                text = text,
                timestamp = System.currentTimeMillis(),
            ),
        )
        // Use the first user message as the conversation title for the drawer.
        if (role == ChatRole.USER) {
            val conversation = dao.conversation(conversationId) ?: return
            if (conversation.title == NEW_CONVERSATION_TITLE) {
                dao.renameConversation(conversationId, text.take(40))
            }
        }
    }

    suspend fun clearMessages(conversationId: Long) = dao.clearMessages(conversationId)

    suspend fun deleteConversation(conversationId: Long) = dao.deleteConversation(conversationId)

    suspend fun history(conversationId: Long): List<ChatTurn> =
        dao.messages(conversationId).map { ChatTurn(it.role.toRole(), it.text) }

    private fun String.toRole(): ChatRole =
        if (equals("kai", ignoreCase = true)) ChatRole.KAI else ChatRole.USER

    companion object {
        const val NEW_CONVERSATION_TITLE = "Nueva conversación"
    }
}

package com.kai.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {

    @Insert
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Query("SELECT * FROM conversations WHERE ownerUid = :ownerUid ORDER BY createdAt DESC")
    fun observeConversations(ownerUid: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id AND ownerUid = :ownerUid LIMIT 1")
    suspend fun conversation(id: Long, ownerUid: String): ConversationEntity?

    @Query("UPDATE conversations SET title = :title WHERE id = :id")
    suspend fun renameConversation(id: Long, title: String)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: Long)

    @Insert
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("SELECT * FROM messages WHERE conversationId = :id ORDER BY timestamp ASC, id ASC")
    fun observeMessages(id: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :id ORDER BY timestamp ASC, id ASC")
    suspend fun messages(id: Long): List<ChatMessageEntity>

    @Query("DELETE FROM messages WHERE conversationId = :id")
    suspend fun clearMessages(id: Long)

    @Query("SELECT COUNT(*) FROM messages WHERE conversationId = :id")
    suspend fun messageCount(id: Long): Int
}

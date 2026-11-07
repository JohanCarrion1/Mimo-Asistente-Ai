package com.kai.app.data.model

/** Mirrors the web app's `ChatTurn` type from src/ai.ts. */
enum class ChatRole { USER, KAI }

data class ChatTurn(
    val role: ChatRole,
    val text: String,
)

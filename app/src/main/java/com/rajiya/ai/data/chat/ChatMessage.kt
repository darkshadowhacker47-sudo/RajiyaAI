package com.rajiya.ai.data.chat

enum class ChatRole(val apiName: String) {
    USER("user"),
    MODEL("model");

    companion object {
        fun fromApiName(name: String?): ChatRole? = entries.firstOrNull { it.apiName == name }
    }
}

data class ChatMessage(
    val id: String,
    val role: ChatRole,
    val text: String,
    val timestamp: Long
)

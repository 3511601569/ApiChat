package com.example.apichat

/** 一条消息。role 取值：system / user / assistant */
data class ChatMessage(
    val role: String,
    val content: String
)

enum class Role(val wire: String) {
    USER("user"),
    ASSISTANT("assistant")
}

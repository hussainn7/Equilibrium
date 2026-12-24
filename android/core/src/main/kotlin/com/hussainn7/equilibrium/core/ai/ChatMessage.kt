package com.hussainn7.equilibrium.core.ai

data class ChatMessage(val role: Role, val text: String) {
    enum class Role(internal val key: String) { USER("user"), ASSISTANT("assistant") }

    companion object {
        fun user(text: String) = ChatMessage(Role.USER, text)
        fun assistant(text: String) = ChatMessage(Role.ASSISTANT, text)
    }
}

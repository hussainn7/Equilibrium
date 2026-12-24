package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.ChatGptLogin
import com.hussainn7.equilibrium.core.ai.Http
import com.hussainn7.equilibrium.core.ai.OpenRouterLogin
import com.hussainn7.equilibrium.core.ai.Provider

/** Where the providers are. With [mock], all of them are at the address of tools/mock-ai. */
class Endpoints(private val mock: String? = null) {
    fun provider(choice: AiChoice): Provider? {
        val provider = choice.provider ?: return null
        return if (mock == null) provider else provider.copy(baseUrl = "$mock/${provider.id}/api/v1")
    }

    fun openRouterLogin(http: Http) =
        if (mock == null) OpenRouterLogin(http) else OpenRouterLogin(http, "$mock/openrouter/auth", "$mock/openrouter/api/v1")

    fun chatGptLogin(http: Http) =
        if (mock == null) ChatGptLogin(http) else ChatGptLogin(http, "$mock/chatgpt/authorize", "$mock/chatgpt/token")
}

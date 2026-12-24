package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiChoice
import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.ChatGptSession
import com.hussainn7.equilibrium.core.ai.queryFields
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Signing in, over real connections to tools/mock-ai. */
class AccountsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val http = UrlConnectionHttp()
    private val browser = LinkBrowser()
    private val key = SecretStoreTest.newKey()
    private val secrets by lazy { SecretStore(folder.root) { key } }
    private val store by lazy { AssistantStore(File(folder.root, "assistant.json")) }

    private fun accounts(browser: Browser = this.browser, mock: String? = mockAi()) =
        Accounts(secrets, store, http, browser, CoroutineScope(SupervisorJob() + Dispatchers.Default), Endpoints(mock))

    private fun problem(work: suspend () -> Unit) = assertFailsWith<AiException> { runBlocking { work() } }.problem

    @Test
    fun openRouterGivesAKey() = runBlocking {
        val accounts = accounts()
        accounts.signInToOpenRouter()
        assertEquals(setOf(AiChoice.OPENROUTER), accounts.connected())
        assertEquals(2, accounts.client(AiChoice.OPENROUTER).models().size)
    }

    @Test
    fun chatGptKeepsItsIdsForTheNextSignIn() = runBlocking {
        val accounts = accounts()
        accounts.signInToChatGpt()
        val first = store.load()
        assertEquals(listOf("gpt-6-luna"), accounts.client(AiChoice.CHATGPT).models().map { it.id })
        accounts.remove(AiChoice.CHATGPT)
        assertEquals(AiProblem.NOT_CONNECTED, problem { accounts.client(AiChoice.CHATGPT) })

        accounts.signInToChatGpt()
        assertEquals(first, store.load())
        assertEquals(first.chatGptClientId, queryFields(browser.pages.last())["client_id"])
        assertEquals(1, accounts.client(AiChoice.CHATGPT).models().size)
    }

    @Test
    fun anOldTokenIsRefreshedOnce() = runBlocking {
        val accounts = accounts()
        accounts.signInToChatGpt()
        val old = session().copy(expiresAt = Instant.now())
        secrets.write(AiChoice.CHATGPT.name, Json.encodeToString(old))
        // The mock accepts each refresh token once, like the real one.
        val models = List(5) { async(Dispatchers.Default) { accounts.client(AiChoice.CHATGPT).models() } }.awaitAll()
        assertTrue(models.all { it.size == 1 })
        assertNotEquals(old.refreshToken, session().refreshToken)

        secrets.write(AiChoice.CHATGPT.name, Json.encodeToString(old))
        assertEquals(AiProblem.BAD_KEY, problem { accounts.client(AiChoice.CHATGPT) })
    }

    @Test
    fun cancellingOnThePageConnectsNothing() = runBlocking {
        browser.link = "Cancel"
        val accounts = accounts()
        assertEquals(AiProblem.SIGN_IN_CANCELLED, problem { accounts.signInToOpenRouter() })
        assertEquals(AiProblem.SIGN_IN_CANCELLED, problem { accounts.signInToChatGpt() })
        assertEquals(emptySet(), accounts.connected())
    }

    @Test
    fun closingThePageOrHavingNoBrowserEndsTheSignIn() {
        assertEquals(AiProblem.SIGN_IN_CANCELLED, problem { accounts(browser { }, mock = null).signInToOpenRouter() })
        val noBrowser = browser { throw AiException(AiProblem.NO_BROWSER) }
        assertEquals(AiProblem.NO_BROWSER, problem { accounts(noBrowser, mock = null).signInToOpenRouter() })
    }

    @Test
    fun aPageThatStaysOpenIsClosedAfterTheReply() = runBlocking {
        var closed = false
        val slow = browser { page ->
            browser.show(page)
            try {
                awaitCancellation()
            } finally {
                closed = true
            }
        }
        accounts(slow).signInToOpenRouter()
        assertTrue(closed)
    }

    @Test
    fun keysThatCannotBeKeysAreNotSent() {
        for (typed in listOf(" ", "two words", "line\nbreak", "schlüssel")) {
            assertEquals(AiProblem.BAD_KEY, problem { accounts(mock = null).addKey(AiChoice.OPENAI, typed) }, typed)
        }
    }

    private fun session(): ChatGptSession = Json.decodeFromString(secrets.read(AiChoice.CHATGPT.name)!!)

    private fun browser(show: suspend (String) -> Unit) = object : Browser {
        override val returnUrl = "app://signed-in"
        override suspend fun show(page: String) = show(page)
    }
}

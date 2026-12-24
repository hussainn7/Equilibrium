package com.hussainn7.equilibrium.ai

import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.ProviderException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SecretStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val key = newKey()
    private val directory by lazy { File(folder.root, "secrets") }
    private val file by lazy { File(directory, "OPENAI") }

    @Test
    fun secretsComeBackButAreNotReadable() {
        SecretStore(directory) { key }.write("OPENAI", "test-secret")
        assertEquals("test-secret", SecretStore(directory) { key }.read("OPENAI"))
        assertFalse("secret" in file.readBytes().decodeToString())
    }

    @Test
    fun secretsThatCannotBeReadCountAsMissing() {
        val store = SecretStore(directory) { key }
        assertNull(store.read("OPENAI"))
        store.write("OPENAI", "test-secret")
        assertNull(SecretStore(directory) { newKey() }.read("OPENAI"))
        file.writeText("short")
        assertNull(store.read("OPENAI"))
        store.write("OPENAI", "test-again")
        assertEquals("test-again", store.read("OPENAI"))
        store.delete("OPENAI")
        assertNull(store.read("OPENAI"))
    }

    @Test
    fun aBrokenKeystoreIsReported() {
        val store = SecretStore(directory) { throw ProviderException("Keystore is gone") }
        assertEquals(AiProblem.NOT_STORED, assertFailsWith<AiException> { store.write("OPENAI", "test-secret") }.problem)
    }

    companion object {
        fun newKey(): SecretKey = KeyGenerator.getInstance("AES").generateKey()
    }
}

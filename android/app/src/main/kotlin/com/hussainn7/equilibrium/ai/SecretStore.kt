package com.hussainn7.equilibrium.ai

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * API keys and sign-ins, one encrypted file each. Every call may block.
 *
 * @param key only asked for when something is read or written.
 */
class SecretStore(private val directory: File, private val key: () -> SecretKey) {
    /** Null when there is none, or when its key is gone and it can't be read any more. */
    fun read(name: String): String? = try {
        val bytes = File(directory, name).readBytes()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes.copyOf(IV_BYTES)))
        String(cipher.doFinal(bytes.drop(IV_BYTES).toByteArray()))
    } catch (_: IOException) {
        null
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: ProviderException) {
        null
    }

    fun write(name: String, value: String) {
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            directory.mkdirs()
            File(directory, name).writeBytes(cipher.iv + cipher.doFinal(value.toByteArray()))
        } catch (e: IOException) {
            throw AiException(AiProblem.NOT_STORED, cause = e)
        } catch (e: GeneralSecurityException) {
            throw AiException(AiProblem.NOT_STORED, cause = e)
        } catch (e: ProviderException) {
            throw AiException(AiProblem.NOT_STORED, cause = e)
        }
    }

    fun delete(name: String) {
        File(directory, name).delete()
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}

/** Made on first use. It never leaves Android's Keystore, so a copy of the files is worth nothing. */
fun keystoreKey(): SecretKey {
    val alias = "equilibrium.ai"
    val provider = "AndroidKeyStore"
    val existing = KeyStore.getInstance(provider).apply { load(null) }.getKey(alias, null)
    if (existing is SecretKey) return existing
    val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    val spec = KeyGenParameterSpec.Builder(alias, purposes)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .build()
    return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, provider).apply { init(spec) }.generateKey()
}

package com.hussainn7.equilibrium.ai

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.hussainn7.equilibrium.core.ai.AiSettings
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** What the assistant remembers, except for keys and sign-ins. */
@Serializable
data class AssistantMemory(
    val settings: AiSettings = AiSettings(),
    /** Wording for Today, by day and state. */
    val briefs: Map<String, String> = emptyMap(),
    /** Names this installation to OpenAI. Made for the first sign-in. */
    val hostId: String? = null,
    /** The id OpenAI gave this installation. It has to stay the same at the next sign-in. */
    val chatGptClientId: String? = null,
)

class AssistantStore(file: File) {
    private val store: DataStore<AssistantMemory> = DataStoreFactory.create(
        serializer = MemorySerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { AssistantMemory() },
        produceFile = { file },
    )

    suspend fun load(): AssistantMemory =
        store.data.catch { if (it is IOException) emit(AssistantMemory()) else throw it }.first()

    suspend fun update(change: (AssistantMemory) -> AssistantMemory) {
        try {
            store.updateData { change(it) }
        } catch (_: IOException) {
            // A full phone. The change holds until the app is closed.
        }
    }
}

private object MemorySerializer : Serializer<AssistantMemory> {
    private val json = Json { ignoreUnknownKeys = true }
    override val defaultValue = AssistantMemory()

    override suspend fun readFrom(input: InputStream): AssistantMemory = try {
        json.decodeFromString(input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable assistant settings", e)
    }

    override suspend fun writeTo(t: AssistantMemory, output: OutputStream) =
        output.write(json.encodeToString(AssistantMemory.serializer(), t).toByteArray())
}

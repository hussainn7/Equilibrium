package com.hussainn7.equilibrium.core.data

import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** The one JSON format for files, exports and widgets. The iOS app reads and writes the same. */
val EquilibriumJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

/** Either the old or the new file survives a crash or an empty battery, never half of one. */
internal fun File.writeAtomically(text: String) {
    val temporary = resolveSibling("$name.tmp")
    temporary.outputStream().use {
        it.write(text.toByteArray())
        it.fd.sync()
    }
    Files.move(temporary.toPath(), toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
}

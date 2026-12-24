package com.hussainn7.equilibrium.ui.settings.files

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.hussainn7.equilibrium.data.AppRepository
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Adding an exported file: the picker, the work and what came of it. */
@Stable
class FileImport internal constructor(remark: String?) {
    var isWorking by mutableStateOf(false)
        internal set

    /** What was added, or why nothing was. */
    var remark by mutableStateOf(remark)

    internal var launch: () -> Unit = {}

    fun choose() {
        remark = null
        launch()
    }
}

/** @param onAdded called once the days are in. */
@Composable
fun rememberFileImport(onAdded: () -> Unit = {}): FileImport {
    val repository = LocalRepository.current
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    // The picker is another app, and Android may rebuild this one behind it.
    var kept by rememberSaveable { mutableStateOf<String?>(null) }
    val import = remember { FileImport(kept) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            import.isWorking = true
            val result = context.addFile(uri, repository)
            import.remark = result.words
            kept = result.words
            import.isWorking = false
            if (result.isAdded) onAdded()
        }
    }
    // Not every app knows the type of the file it holds.
    import.launch = { picker.launch(arrayOf(ExportedFiles.TYPE, "text/*", "application/octet-stream")) }
    return import
}

private data class ImportResult(val words: String, val isAdded: Boolean)

private suspend fun Context.addFile(uri: Uri, repository: AppRepository): ImportResult {
    val text = try {
        withContext(Dispatchers.IO) { read(uri) }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } ?: return ImportResult("The file couldn’t be read.", isAdded = false)
    val wasDemo = repository.settings.value.isDemo
    val file = repository.importJson(text).await()
    if (file == null) {
        // Said here, next to the button, instead of on Today.
        val problem = repository.problem.value?.message ?: "The file couldn’t be added."
        repository.dismissProblem()
        return ImportResult(problem, isAdded = false)
    }
    return ImportResult(addedWords(file.days.size, file.journal.size, wasDemo), isAdded = file.days.isNotEmpty() || file.journal.isNotEmpty())
}

/** Null when it is far larger than any export. */
private fun Context.read(uri: Uri): String? {
    val size = contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: return null
    if (size > LARGEST_FILE) return null
    return contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
}

private const val LARGEST_FILE = 200_000_000L

/** "Added 90 days and notes on 12 days." */
internal fun addedWords(days: Int, notes: Int, endedDemo: Boolean): String {
    fun count(n: Int) = if (n == 1) "1 day" else "$n days"
    val added = when {
        days == 0 && notes == 0 -> return "There are no days and no notes in this file."
        notes == 0 -> "Added ${count(days)}."
        days == 0 -> "Added notes on ${count(notes)}."
        else -> "Added ${count(days)} and notes on ${count(notes)}."
    }
    return if (endedDemo) "$added The demo has ended." else added
}

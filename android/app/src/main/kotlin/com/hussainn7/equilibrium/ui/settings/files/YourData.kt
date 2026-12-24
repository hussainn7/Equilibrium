package com.hussainn7.equilibrium.ui.settings.files

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.Icon
import com.hussainn7.equilibrium.ui.design.IconKind
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.QuietButton
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.settings.PageRow
import com.hussainn7.equilibrium.ui.settings.SettingsPage
import com.hussainn7.equilibrium.ui.settings.controls.FoldingRow
import com.hussainn7.equilibrium.ui.settings.controls.Hairline
import com.hussainn7.equilibrium.ui.settings.controls.Notice
import com.hussainn7.equilibrium.ui.settings.controls.RowSection
import com.hussainn7.equilibrium.ui.settings.controls.SmallPrint
import com.hussainn7.equilibrium.ui.settings.controls.WorkingMark
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.open
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun YourData() {
    val import = rememberFileImport()
    var isExporting by rememberSaveable { mutableStateOf(false) }
    val isDemo = LocalApp.current.settings.isDemo
    val context = LocalContext.current
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { ExportedFiles.removeOld(context) } }
    RowSection("Your data is yours") {
        FoldingRow(
            "Export as a file", if (isDemo) "the made-up days" else "all days and notes", isExporting, { isExporting = !isExporting },
        ) { ExportButtons() }
        Hairline()
        LineRow("Add a file", { import.choose() }, detail = "an export from any phone", showsArrow = false, isEnabled = !import.isWorking) {
            if (import.isWorking) WorkingMark() else Icon(IconKind.PLUS, color = palette.ink2)
        }
        import.remark?.let { Notice(it, Modifier.padding(start = margin, end = margin, top = 4.dp, bottom = 18.dp)) }
        Hairline()
        PageRow("Erase everything", SettingsPage.Erase)
    }
}

/** Many phones offer no way to keep a file in the share sheet, so that has a button of its own. */
@Composable
private fun ExportButtons() {
    val repository = LocalRepository.current
    val today = LocalApp.current.today
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isWorking by remember { mutableStateOf(false) }
    var remark by rememberSaveable { mutableStateOf<String?>(null) }

    fun work(action: suspend () -> String?) {
        isWorking = true
        remark = null
        scope.launch {
            remark = try {
                action()
            } catch (e: IOException) {
                "The file couldn’t be written: ${e.message}"
            }
            isWorking = false
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportedFiles.TYPE)) { uri ->
        if (uri != null) {
            work {
                context.save(repository.exportJson(), uri)
                "The file is saved."
            }
        }
    }

    Column(Modifier.padding(start = margin, end = margin, bottom = 10.dp)) {
        SmallPrint("One file that any phone with Equilibrium can read. It isn’t locked, so keep it where only you can open it.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            QuietButton("Save on this phone", { picker.launch(ExportedFiles.name(today)) }, enabled = !isWorking)
            QuietButton(
                "Share",
                {
                    work {
                        val json = repository.exportJson()
                        val file = withContext(Dispatchers.IO) { ExportedFiles.write(context, json, today) }
                        context.open(ExportedFiles.shareIntent(context, file))
                        null
                    }
                },
                enabled = !isWorking,
            )
        }
        remark?.let { Notice(it, Modifier.padding(top = 4.dp, bottom = 10.dp)) }
    }
}

/** Half a file would be worse than none, so turning the phone doesn't stop this. */
private suspend fun Context.save(text: String, uri: Uri) = withContext(Dispatchers.IO + NonCancellable) {
    val stream = contentResolver.openOutputStream(uri, "wt") ?: throw IOException("the place is gone")
    stream.use { it.write(text.encodeToByteArray()) }
}

package com.hussainn7.equilibrium.ui.settings.files

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * The copies made for the share sheet. They hold everything, so they don't stay around. The
 * app never hears when the other side has read one, so each goes with the next visit.
 */
object ExportedFiles {
    /** Long enough for a slow upload. */
    private const val KEEP_MILLIS = 60 * 60 * 1000L

    fun name(today: String): String = "Equilibrium $today.json"

    fun write(context: Context, json: String, today: String): File {
        removeAll(context)
        return File(folder(context).apply { mkdirs() }, name(today)).apply { writeText(json) }
    }

    fun shareIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType(TYPE).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The share sheet itself reads the name of the file from here.
        send.clipData = ClipData.newUri(context.contentResolver, file.name, uri)
        return Intent.createChooser(send, null)
    }

    fun removeOld(context: Context, now: Long = System.currentTimeMillis()) {
        folder(context).listFiles()?.filter { now - it.lastModified() > KEEP_MILLIS }?.forEach { it.delete() }
    }

    fun removeAll(context: Context) {
        folder(context).deleteRecursively()
    }

    private fun folder(context: Context) = File(context.cacheDir, "exports")

    const val TYPE = "application/json"
}

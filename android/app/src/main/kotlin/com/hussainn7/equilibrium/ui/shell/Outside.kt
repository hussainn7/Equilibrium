package com.hussainn7.equilibrium.ui.shell

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import android.widget.Toast
import androidx.core.content.getSystemService
import androidx.core.net.toUri

/** Leaves the app. Some phones come without a store, a browser or a settings page. */
fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "This phone has no app for that.", Toast.LENGTH_LONG).show()
    }
}

fun Context.browse(address: String) = open(Intent(Intent.ACTION_VIEW, address.toUri()))

/** @param isPrivate keeps the text out of the preview Android shows after copying. */
fun Context.copy(text: String, isPrivate: Boolean = false) {
    val clip = ClipData.newPlainText("Equilibrium", text)
    if (isPrivate) clip.description.extras = PersistableBundle().apply { putBoolean(IS_SENSITIVE, true) }
    getSystemService<ClipboardManager>()?.setPrimaryClip(clip)
}

/** What was copied last, or null when that was no text. */
fun Context.pasted(): String? =
    getSystemService<ClipboardManager>()?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
        ?.coerceToText(this)?.toString()?.trim()?.ifEmpty { null }

/** [ClipDescription.EXTRA_IS_SENSITIVE], which older versions of Android know by this name only. */
private const val IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"

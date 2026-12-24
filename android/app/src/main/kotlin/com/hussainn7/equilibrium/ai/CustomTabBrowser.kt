package com.hussainn7.equilibrium.ai

import android.content.Context
import android.content.Intent

/** Shows sign-in pages in a Custom Tab on top of the app, with the person's own browser and its passwords. */
class CustomTabBrowser(private val context: Context) : Browser {
    override val returnUrl = "${context.packageName}://signed-in"

    override suspend fun show(page: String) {
        val visit = SignInActivity.Visit(page)
        SignInActivity.visit = visit
        bringUpActivity()
        try {
            visit.end.await()
        } finally {
            SignInActivity.visit = null
            // Browsers may refuse to follow the link back. Coming up again removes the tab too.
            if (!visit.end.isCompleted) bringUpActivity()
        }
    }

    private fun bringUpActivity() =
        context.startActivity(Intent(context, SignInActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

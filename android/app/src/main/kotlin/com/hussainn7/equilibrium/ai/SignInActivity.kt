package com.hussainn7.equilibrium.ai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import kotlinx.coroutines.CompletableDeferred

/**
 * Invisible. It lies under the sign-in page and ends with it: when the person closes the
 * page, or when the browser follows the link back, which removes everything above this.
 */
class SignInActivity : Activity() {
    class Visit(val page: String) {
        val end = CompletableDeferred<Unit>()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = visit?.page
        // Restored under a page that was closed, or opened by a link while nobody is signing in.
        if (savedInstanceState != null || page == null) finish() else open(page)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        finish()
    }

    override fun onRestart() {
        super.onRestart()
        finish()
    }

    override fun finish() {
        visit?.end?.complete(Unit)
        super.finish()
    }

    private fun open(page: String) {
        val tab = CustomTabsIntent.Builder().build()
        // Asks for a browser by name. Otherwise the provider's own app could take the link and lose the way back.
        tab.intent.setPackage(CustomTabsClient.getPackageName(this, null))
        try {
            tab.launchUrl(this, page.toUri())
        } catch (_: ActivityNotFoundException) {
            visit?.end?.completeExceptionally(AiException(AiProblem.NO_BROWSER))
            finish()
        }
    }

    companion object {
        /** The page to show. Not part of the intent, because other apps can start this activity. */
        @Volatile
        internal var visit: Visit? = null
    }
}

package com.hussainn7.equilibrium

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussainn7.equilibrium.data.Theme
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.EquilibriumTheme
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.enamel
import com.hussainn7.equilibrium.ui.settings.controls.Opening
import com.hussainn7.equilibrium.ui.shell.HeaderRule
import com.hussainn7.equilibrium.ui.shell.SheetHeader
import com.hussainn7.equilibrium.ui.shell.page

/** Opened from Health Connect when someone asks why Equilibrium wants their data. */
class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as EquilibriumApp).repository
        enableEdgeToEdge()
        setContent {
            val settings by repository.settings.collectAsStateWithLifecycle()
            val isDark = when (settings.theme) {
                Theme.SYSTEM -> isSystemInDarkTheme()
                Theme.LIGHT -> false
                Theme.DARK -> true
            }
            LaunchedEffect(isDark) { drawBehindBars(isDark) }
            EquilibriumTheme(isDark) { Rationale(onClose = ::finish) }
        }
    }

    private fun drawBehindBars(isDark: Boolean) {
        val bars = if (isDark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
    }
}

@Composable
private fun Rationale(onClose: () -> Unit) {
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().enamel().statusBarsPadding()) {
        SheetHeader(stringResource(R.string.app_name), onClose, Modifier.page())
        HeaderRule(scroll)
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Column(Modifier.page().navigationBarsPadding()) {
                Opening(stringResource(R.string.rationale_title), stringResource(R.string.rationale_why))
                EngravedRule()
                Part(stringResource(R.string.rationale_where_title)) { Text(stringResource(R.string.rationale_where), Role.REASON) }
                Part(stringResource(R.string.rationale_choice_title)) { Text(stringResource(R.string.rationale_choice), Role.REASON) }
            }
        }
    }
}

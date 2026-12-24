package com.hussainn7.equilibrium.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.core.engine.Words
import com.hussainn7.equilibrium.core.model.Night
import com.hussainn7.equilibrium.ui.design.HeroVial
import com.hussainn7.equilibrium.ui.design.LineRow
import com.hussainn7.equilibrium.ui.design.NightRuler
import com.hussainn7.equilibrium.ui.design.Part
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.StaticVial
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.VialReading
import com.hussainn7.equilibrium.ui.design.VialSize
import com.hussainn7.equilibrium.ui.design.VitalsGlyph
import com.hussainn7.equilibrium.ui.design.deviation
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalNavigator
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.Route

@Composable
fun TodayScreen() {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val day = app.summary(app.today) ?: return
    val brief = LocalRepository.current.brief(app.today) ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()) {
        Text(brief.headline, Role.VERDICT, Modifier.padding(start = margin, end = margin, top = 60.dp))
        Text(brief.detail, Role.REASON, Modifier.padding(start = margin, end = margin, top = 8.dp))
        Spacer(Modifier.height(36.dp))
        HeroVial(VialReading.of(day), app.today)
        LineRow("Vitals", { navigator.open(Route.Vitals(app.today)) }, detail = Words.vitals(day.vitals)) {
            VitalsGlyph(day.vitals.map { it.deviation })
        }
        day.record.mainSleep?.let { Part("Last night") { NightRuler(Night.of(it)) } }
        Part("This week") {
            for (d in app.history(app.today, 7)) StaticVial(VialReading.of(d), VialSize.ROW, Modifier.padding(end = 60.dp))
            StaticVial(VialReading.of(day), VialSize.MEDIUM, Modifier)
        }
        LineRow("Settings", { navigator.open(Route.Settings) })
    }
}

package com.hussainn7.equilibrium.ui.welcome

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import com.hussainn7.equilibrium.ui.design.PrimaryButton
import com.hussainn7.equilibrium.ui.design.enamel
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.shell.LocalRepository

@Composable
fun WelcomeFlow() {
    val repository = LocalRepository.current
    Column(Modifier.fillMaxSize().enamel().safeDrawingPadding().padding(margin)) {
        PrimaryButton("Look around with demo data", {
            repository.startDemo()
            repository.updateSettings { it.copy(onboarded = true) }
        })
    }
}

package com.hussainn7.equilibrium

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.data.AppProblem
import com.hussainn7.equilibrium.data.AppRepository
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import java.util.Locale

/** A bare screen to check the data layer with. The real interface replaces this file. */
class MainActivity : ComponentActivity() {
    private val repository get() = (application as EquilibriumApp).repository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { DataCheck(repository) } } }
    }

    override fun onStart() {
        super.onStart()
        repository.refresh()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataCheck(repository: AppRepository) {
    val settings by repository.settings.collectAsStateWithLifecycle()
    val summaries by repository.summaries.collectAsStateWithLifecycle()
    val sync by repository.sync.collectAsStateWithLifecycle()
    val problem by repository.problem.collectAsStateWithLifecycle()
    val today by repository.today.collectAsStateWithLifecycle()
    var daysBack by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(HealthConnectAccess.requestContract()) { repository.connect() }
    val permissions = repository.health.permissions
    val context = LocalContext.current
    val key = DayKey.addDays(today, -daysBack)

    Column(
        Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ repository.startDemo() }) { Text("Demo") }
            Button({ ask.launch(permissions.data) }) { Text("Connect") }
            Button({ ask.launch(permissions.history) }) { Text("History") }
            Button({ ask.launch(permissions.background) }) { Text("Background") }
            Button({ repository.sync() }) { Text("Sync") }
            Button({ repository.wipe() }) { Text("Wipe") }
            Button({ daysBack += 1 }) { Text("Earlier") }
            Button({ daysBack = (daysBack - 1).coerceAtLeast(0) }) { Text("Later") }
        }
        Text("Health Connect ${repository.health.status}, source ${settings.source}, ${summaries.size} days")
        Text("Syncing ${sync.isSyncing} ${sync.progress?.run { "$done/$total" }.orEmpty()}, last ${sync.lastSync}")
        problem?.let { Text("Problem: ${it.message}", color = MaterialTheme.colorScheme.error) }
        when (problem?.fix) {
            AppProblem.Fix.INSTALL_HEALTH_CONNECT -> HealthConnectAccess.installIntent(context)
            AppProblem.Fix.OPEN_HEALTH_CONNECT -> HealthConnectAccess.manageIntent()
            null -> null
        }?.let { intent -> Button({ context.startActivity(intent) }) { Text("Fix") } }
        Text(key, style = MaterialTheme.typography.titleLarge)
        remember(summaries, key) { repository.brief(key) }?.let {
            Text(it.headline, style = MaterialTheme.typography.titleMedium)
            Text(it.detail)
            it.action?.let { action -> Text(action) }
        }
        summaries[key]?.let { Text(numbers(it)) }
        for (entry in sync.log) Text("${entry.metric.label}: ${entry.outcome} ${entry.days} ${entry.message.orEmpty()}")
    }
}

private fun numbers(day: DaySummary): String = buildString {
    fun line(name: String, vararg values: Any?) = appendLine(
        "$name: " + values.joinToString(" / ") { if (it is Double) String.format(Locale.US, "%.2f", it) else "$it" },
    )
    with(day.record) {
        line("Recovery, load, target", day.recovery?.score, day.load.score, day.balance.targetLow, day.balance.targetHigh)
        line("Sleep score, slept, need", day.sleep?.score, day.sleep?.sleptMinutes, day.sleep?.needMinutes)
        line("HRV, resting HR", hrv, restingHR)
        line("Breathing, SpO₂, skin", respiratoryRate, spo2, skinTemp)
        line("Steps, meters, kcal", steps, distanceMeters, activeCalories)
        line("VO₂ max, HR samples", vo2Max, hrSamples.size)
        for (sleep in sleepSessions) line("Sleep", sleep.start, sleep.end, "${sleep.stages.size} stages")
        for (it in workouts) line(it.name, it.durationMinutes, it.averageHR, it.calories, it.distanceMeters, it.load)
    }
}

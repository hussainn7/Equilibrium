package com.hussainn7.equilibrium.ui.settings.data

import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.hussainn7.equilibrium.core.data.SyncMetric
import com.hussainn7.equilibrium.data.health.HealthAccess
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import com.hussainn7.equilibrium.data.health.HealthPermissions
import com.hussainn7.equilibrium.data.health.HealthStatus
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.open
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What Health Connect lets the app read. */
@Immutable
data class Access(
    val status: HealthStatus,
    val granted: Set<String> = emptySet(),
    val wanted: HealthPermissions = HealthPermissions(emptySet(), emptySet(), emptySet()),
) {
    val sharesData: Boolean get() = granted.any { it in wanted.data }
    val lacksHistory: Boolean get() = wanted.history.any { it !in granted }
    val lacksBackground: Boolean get() = wanted.background.any { it !in granted }

    /** Not every phone can do this, even when nothing was refused. */
    val syncsWhileClosed: Boolean get() = wanted.background.isNotEmpty() && !lacksBackground

    /** Everything beyond the data itself that hasn't been allowed yet. */
    val extras: Set<String> get() = wanted.history + wanted.background - granted

    /** What was left out in Health Connect, of the kinds that matter for a score. */
    val refused: List<SyncMetric> get() = shownMetrics.filter { !shares(it) }

    /** True as well for what this phone doesn't know, because nobody has refused it. */
    fun shares(metric: SyncMetric): Boolean {
        val permission = permissionOf(metric)
        return permission in granted || permission !in wanted.data
    }

    companion object {
        suspend fun read(health: HealthAccess): Access = withContext(Dispatchers.Default) {
            val status = health.status
            if (status != HealthStatus.AVAILABLE) return@withContext Access(status)
            val granted = try {
                health.granted()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptySet() // The sync says what is wrong with Health Connect.
            }
            Access(status, granted, health.permissions)
        }
    }
}

/** Kinds that matter for a score. Distance and calories would only make lists longer. */
val shownMetrics = listOf(
    SyncMetric.SLEEP, SyncMetric.HRV, SyncMetric.RESTING_HR, SyncMetric.RESPIRATORY_RATE, SyncMetric.SKIN_TEMP,
    SyncMetric.HEART_RATE, SyncMetric.WORKOUTS, SyncMetric.STEPS, SyncMetric.SPO2,
)

private val permissions: Map<SyncMetric, String> by lazy {
    mapOf(
        SyncMetric.SLEEP to SleepSessionRecord::class,
        SyncMetric.HRV to HeartRateVariabilityRmssdRecord::class,
        SyncMetric.RESTING_HR to RestingHeartRateRecord::class,
        SyncMetric.RESPIRATORY_RATE to RespiratoryRateRecord::class,
        SyncMetric.SPO2 to OxygenSaturationRecord::class,
        SyncMetric.SKIN_TEMP to SkinTemperatureRecord::class,
        SyncMetric.WORKOUTS to ExerciseSessionRecord::class,
        SyncMetric.STEPS to StepsRecord::class,
        SyncMetric.DISTANCE to DistanceRecord::class,
        SyncMetric.CALORIES to ActiveCaloriesBurnedRecord::class,
        SyncMetric.VO2_MAX to Vo2MaxRecord::class,
        SyncMetric.HEART_RATE to HeartRateRecord::class,
    ).mapValues { HealthPermission.getReadPermission(it.value) }
}

private fun permissionOf(metric: SyncMetric): String = permissions.getValue(metric)

/** Looks again whenever the app comes to the front. Null until the first look is done. */
@Composable
fun rememberAccess(): State<Access?> {
    val health = LocalRepository.current.health
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(null, health, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { value = Access.read(health) }
    }
}

/**
 * Asks Android for permissions.
 *
 * @param onAnswer gets what is granted now, and whether Android answered by itself: after two
 *   refusals it no longer shows the question.
 */
@Composable
fun rememberPermissionRequest(onAnswer: (granted: Set<String>, isSilent: Boolean) -> Unit): (Set<String>) -> Unit {
    // Survives the app being rebuilt behind the question.
    var askedAt by rememberSaveable { mutableLongStateOf(0) }
    val answer by rememberUpdatedState(onAnswer)
    val launcher = rememberLauncherForActivityResult(remember { HealthConnectAccess.requestContract() }) { granted ->
        answer(granted, granted.isEmpty() && SystemClock.elapsedRealtime() - askedAt < FASTEST_ANSWER)
    }
    return remember(launcher) {
        { wanted ->
            askedAt = SystemClock.elapsedRealtime()
            launcher.launch(wanted)
        }
    }
}

/** For something that would be nice to have. Where Android stays silent, Health Connect itself opens. */
@Composable
fun rememberExtraRequest(): (Set<String>) -> Unit {
    val repository = LocalRepository.current
    val context = LocalContext.current
    return rememberPermissionRequest { granted, isSilent ->
        if (granted.isNotEmpty()) repository.sync() else if (isSilent) context.open(HealthConnectAccess.manageIntent())
    }
}

/** Nobody reads and refuses a question in less time than this, in milliseconds. */
private const val FASTEST_ANSWER = 700

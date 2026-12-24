package com.hussainn7.equilibrium.ui.welcome

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussainn7.equilibrium.data.AppProblem
import com.hussainn7.equilibrium.data.AppRepository
import com.hussainn7.equilibrium.data.health.HealthConnectAccess
import com.hussainn7.equilibrium.data.health.HealthStatus
import com.hussainn7.equilibrium.ui.settings.data.Access
import com.hussainn7.equilibrium.ui.settings.data.FoundData
import com.hussainn7.equilibrium.ui.settings.data.rememberAccess
import com.hussainn7.equilibrium.ui.settings.data.rememberPermissionRequest
import com.hussainn7.equilibrium.ui.shell.LocalApp
import com.hussainn7.equilibrium.ui.shell.LocalRepository
import com.hussainn7.equilibrium.ui.shell.open
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the screen shows on the way to real data. */
internal sealed interface Stage {
    data object Steps : Stage
    data object Reading : Stage
    data class Found(val data: FoundData) : Stage

    /** Reading worked, and there was nothing. */
    data object Nothing : Stage
    data class Failed(val problem: AppProblem) : Stage
}

/** Why nothing is connected although someone tried. */
internal enum class Refusal {
    ONCE,

    /** Android no longer shows the question, so only Health Connect itself helps. */
    FOR_GOOD,
}

/**
 * @param before when the last sync before this try was, in milliseconds.
 * @param found null while it is being counted.
 */
internal fun stage(
    hasTried: Boolean, isBusy: Boolean, before: Long?, lastSync: Long?, found: FoundData?, problem: AppProblem?,
): Stage = when {
    !hasTried -> Stage.Steps
    isBusy || found == null -> Stage.Reading
    lastSync != null && lastSync != before -> if (found.isEmpty) Stage.Nothing else Stage.Found(found)
    problem != null -> Stage.Failed(problem)
    else -> Stage.Steps
}

/** One way through the questions of Android and Health Connect, up to what was found. */
@Stable
internal class Connecting(
    private val repository: AppRepository,
    private val context: Context,
    private val scope: CoroutineScope,
    kept: Kept,
) {
    /** Outlives the app being rebuilt behind a question of Android. */
    class Kept(val hasTried: MutableState<Boolean>, val before: MutableState<Long?>, val refusal: MutableState<Refusal?>)

    var hasTried by kept.hasTried
        private set
    var before by kept.before
        private set
    var refusal by kept.refusal
        private set
    var isWorking by mutableStateOf(false)
        private set

    /** Null until the first look at Health Connect is done. */
    var access by mutableStateOf<Access?>(null)
        private set

    /** Something was allowed before that first look, because Android had rebuilt the app behind its question. */
    private var isAllowed = false
    internal var askForData: (Set<String>) -> Unit = {}
    internal var askForExtras: (Set<String>) -> Unit = {}

    /** The button at the bottom: whatever leads on from here. */
    fun goOn() {
        val access = access ?: return
        when {
            access.status != HealthStatus.AVAILABLE -> context.open(HealthConnectAccess.installIntent(context))
            access.sharesData -> askForRest(access)
            refusal == Refusal.FOR_GOOD -> context.open(HealthConnectAccess.manageIntent())
            else -> askForData(access.wanted.data)
        }
    }

    internal fun answered(granted: Set<String>, isSilent: Boolean) {
        val access = access
        when {
            granted.isEmpty() -> refusal = if (isSilent || refusal != null) Refusal.FOR_GOOD else Refusal.ONCE
            access == null -> isAllowed = true
            else -> askForRest(access.copy(granted = access.granted + granted))
        }
    }

    internal fun looked(access: Access?) {
        this.access = access
        if (access?.sharesData != true) return
        // Back from Health Connect, where it was allowed.
        if (refusal == Refusal.FOR_GOOD) read() else if (isAllowed) askForRest(access)
        isAllowed = false
    }

    private fun askForRest(access: Access) {
        if (access.extras.isEmpty()) read() else askForExtras(access.extras)
    }

    fun read() {
        before = repository.sync.value.lastSync?.toEpochMilli()
        refusal = null
        hasTried = true
        follow(repository.connect())
    }

    /** The permission is fine and only the data was missing. */
    fun lookAgain() = follow(repository.sync())

    /** Looking takes a moment even when there is nothing, or it would seem that nobody looked. */
    private fun follow(job: Job) {
        isWorking = true
        scope.launch {
            delay(SHORTEST_LOOK)
            job.join()
            isWorking = false
        }
    }
}

/** @param isUnderWay someone already said yes, before the app was closed. */
@Composable
internal fun rememberConnecting(isUnderWay: Boolean): Connecting {
    val repository = LocalRepository.current
    val context = LocalContext.current
    val kept = Connecting.Kept(
        rememberSaveable { mutableStateOf(isUnderWay) }, rememberSaveable { mutableStateOf<Long?>(null) },
        rememberSaveable { mutableStateOf<Refusal?>(null) },
    )
    val scope = rememberCoroutineScope()
    val connecting = remember(repository, context) { Connecting(repository, context, scope, kept) }
    val access by rememberAccess()
    connecting.askForData = rememberPermissionRequest(connecting::answered)
    connecting.askForExtras = rememberPermissionRequest { _, _ -> connecting.read() }
    LaunchedEffect(access) { connecting.looked(access) }
    return connecting
}

/** Follows the sync and counts what it brought. */
@Composable
internal fun Connecting.currentStage(): Stage {
    val app = LocalApp.current
    val days by LocalRepository.current.days.collectAsStateWithLifecycle()
    val isBusy = isWorking || app.sync.isSyncing
    // Forgotten at once when the days change, so that an old count never shows as the result.
    val found = remember(days, isBusy) { mutableStateOf<FoundData?>(null) }
    LaunchedEffect(found) {
        if (!isBusy) found.value = withContext(Dispatchers.Default) { FoundData.count(days, app.today) }
    }
    val stage = stage(hasTried, isBusy, before, app.sync.lastSync?.toEpochMilli(), found.value, app.problem)
    val current by rememberUpdatedState(stage)
    // Whoever comes back from Google Health wants to know whether it helped.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { if (current == Stage.Nothing) lookAgain() }
    return stage
}

/** In milliseconds. */
private const val SHORTEST_LOOK = 700L

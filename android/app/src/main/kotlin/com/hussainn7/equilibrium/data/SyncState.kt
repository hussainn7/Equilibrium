package com.hussainn7.equilibrium.data

import com.hussainn7.equilibrium.core.data.SyncLogEntry
import com.hussainn7.equilibrium.core.data.SyncProgress
import java.time.Instant

data class SyncState(
    val isSyncing: Boolean = false,
    /** Null until the first step of a running sync is known. */
    val progress: SyncProgress? = null,
    val lastSync: Instant? = null,
    /** How each metric fared in the last sync. */
    val log: List<SyncLogEntry> = emptyList(),
)

/** What went wrong, in words for the person using the app. */
data class AppProblem(val message: String, val fix: Fix? = null) {
    enum class Fix { INSTALL_HEALTH_CONNECT, OPEN_HEALTH_CONNECT }
}

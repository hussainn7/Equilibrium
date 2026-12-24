package com.hussainn7.equilibrium.data

import com.hussainn7.equilibrium.core.engine.AnalysisConfig
import com.hussainn7.equilibrium.core.engine.LoadConfig
import com.hussainn7.equilibrium.core.engine.SleepConfig

enum class Theme { SYSTEM, LIGHT, DARK }

/** Where data comes from. One source at a time, so baselines stay comparable. */
enum class DataSource { NONE, DEMO, HEALTH_CONNECT }

/** Everything the person can change. */
data class Settings(
    val source: DataSource = DataSource.NONE,
    val onboarded: Boolean = false,
    val age: Int = 30,
    /** Null means "estimate from age". */
    val maxHeartRate: Int? = null,
    val sleepNeedMinutes: Double = 456.0,
    val theme: Theme = Theme.SYSTEM,
    /** Show words instead of scores. */
    val hideScores: Boolean = false,
    /** Which parts Today shows and in which order. Empty until someone changes it. */
    val todayLayout: String = "",
) {
    val isDemo: Boolean get() = source == DataSource.DEMO
    val isConnected: Boolean get() = source == DataSource.HEALTH_CONNECT

    val analysis: AnalysisConfig
        get() = AnalysisConfig(
            load = LoadConfig(age = age, maxHROverride = maxHeartRate?.toDouble()),
            sleep = SleepConfig(baseNeedMinutes = sleepNeedMinutes),
        )
}

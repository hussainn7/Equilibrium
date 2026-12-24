package com.hussainn7.equilibrium.ui.today.night

import com.hussainn7.equilibrium.core.engine.DaySummary
import com.hussainn7.equilibrium.core.engine.Vital
import com.hussainn7.equilibrium.core.engine.VitalReading
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.ui.charts.ChartScale
import com.hussainn7.equilibrium.ui.charts.Say
import kotlin.math.floor

/** One vital on one night, next to the 30 nights up to it. */
class VitalStory(val vital: Vital, day: String, summary: (String) -> DaySummary?) {
    val reading: VitalReading? = summary(day)?.vital(vital)

    /** Skin temperature is drawn as the difference from this night's usual. */
    private val zero: Double = if (vital.isRelative) reading?.normal ?: 0.0 else 0.0

    /** The value of this night, once it means something. */
    val value: Double? = reading?.value?.takeIf { !vital.isRelative || reading.normal != null }?.let { it - zero }

    val usual: ClosedFloatingPointRange<Double>? = reading?.let { r ->
        val low = r.low
        val high = r.high
        if (low == null || high == null) null else low - zero..high - zero
    }

    val points: List<Pair<String, Double?>> = run {
        // Two ways of measuring HRV give different numbers, so only one kind shares a line.
        val kind = summary(day)?.record?.hrvKind
        DayKey.last(30, day).map { key ->
            val record = summary(key)?.record
            val isComparable = (vital != Vital.HRV || kind == null || record?.hrvKind == kind) && (!vital.isRelative || reading?.normal != null)
            key to record?.takeIf { isComparable }?.let(vital::value)?.let { it - zero }
        }
    }

    /** Blood oxygen ends at 100 %, so its scale does too. */
    val scale: ChartScale? = if (vital != Vital.SPO2) null else {
        val lowest = (points.mapNotNull { it.second } + listOfNotNull(usual?.start) + 95.0).min()
        ChartScale.covering(floor(lowest / 5) * 5..100.0, step = 5.0)
    }

    /** For the axis and the value under the finger. */
    fun label(value: Double): String = if (vital.isRelative) Say.signed(value, 1) else vital.number(value)

    fun labelWithUnit(value: Double): String = "${label(value)} ${vital.unitWord}"
}

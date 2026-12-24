package com.hussainn7.equilibrium.today

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hussainn7.equilibrium.EquilibriumApp
import com.hussainn7.equilibrium.core.data.DemoData
import com.hussainn7.equilibrium.core.data.EquilibriumJson
import com.hussainn7.equilibrium.core.data.Export
import com.hussainn7.equilibrium.core.model.DayRecord
import com.hussainn7.equilibrium.core.model.SleepSession
import com.hussainn7.equilibrium.data.AppClock
import com.hussainn7.equilibrium.data.AppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Shows the screens at any time and in states that are hard to wait for. Open the app afterwards.
 *
 * `-e time 2026-12-24T21:40` moves the clock of the app until its process ends; `-e time now` puts it back.
 * `-e state <name>` replaces everything stored in the app with that state.
 */
class TodayLab : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.getStringExtra("time")?.let(::moveClock)
        val repository = (context.applicationContext as EquilibriumApp).repository
        val state = intent.getStringExtra("state")
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            if (state != null) repository.show(state) else if (repository.settings.value.isDemo) repository.startDemo().join()
            repository.refresh().join()
            result.finish()
        }
    }

    private fun moveClock(time: String) {
        if (time == "now") {
            AppClock.source = Instant::now
            return
        }
        val offset = Duration.between(Instant.now(), LocalDateTime.parse(time).atZone(ZoneId.systemDefault()))
        AppClock.source = { Instant.now() + offset }
    }

    private suspend fun AppRepository.show(state: String) {
        if (state == "words" || state == "numbers") {
            updateSettings { it.copy(hideScores = state == "words") }.join()
            return
        }
        wipe().join()
        updateSettings { it.copy(onboarded = true) }.join()
        if (state == "empty") return
        if (state == "demo") {
            startDemo().join()
            return
        }
        if (state == "connected") {
            connect().join()
            return
        }
        val demo = DemoData.generate(now = AppClock.now())
        val days = demo.days.values.toList()
        val shown = when (state) {
            "learning" -> days.takeLast(3)
            "oneday" -> days.takeLast(1)
            "nonight" -> days.dropLast(1) + days.last().withoutNight()
            "naps" -> days.map { it.withNaps() }
            "nostages" -> days.map { day -> day.copy(sleepSessions = day.sleepSessions.map { it.copy(stages = emptyList()) }) }
            "noheart" -> days.map { it.copy(hrSamples = emptyList(), zoneMinutes = null) }
            else -> days
        }
        importJson(EquilibriumJson.encodeToString(Export(days = shown.associateBy { it.date }, journal = demo.journal))).join()
    }

    private fun DayRecord.withoutNight(): DayRecord = copy(
        sleepSessions = emptyList(), hrv = null, hrvKind = null, restingHR = null, respiratoryRate = null, spo2 = null, skinTemp = null,
    )

    private fun DayRecord.withNaps(): DayRecord {
        val night = mainSleep ?: return this
        fun nap(hoursAfter: Long, minutes: Long): SleepSession {
            val start = night.end + Duration.ofHours(hoursAfter)
            val end = start + Duration.ofMinutes(minutes)
            return SleepSession("nap-$date-$hoursAfter", start, end, minutes - 4.0, 4.0, isMainSleep = false)
        }
        return copy(sleepSessions = sleepSessions + nap(4, 34) + nap(6, 71))
    }
}

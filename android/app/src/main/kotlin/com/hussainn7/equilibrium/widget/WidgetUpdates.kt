package com.hussainn7.equilibrium.widget

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.core.content.getSystemService
import androidx.core.os.BundleCompat
import com.hussainn7.equilibrium.core.data.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant

/** Draws the widgets on the home screen, one request after the other and never on the main thread. */
object WidgetUpdates {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val turn = Mutex()
    private val waiting = mutableSetOf<Int>()

    /**
     * Draws these widgets again, or all of them. Requests that arrive while one is running are
     * answered together, so resizing never falls behind the finger.
     */
    fun request(context: Context, ids: IntArray? = null): Job {
        val app = context.applicationContext
        return scope.launch {
            val manager = AppWidgetManager.getInstance(app) ?: return@launch // Some devices have no widgets.
            val wanted = (ids ?: manager.placed(app).keys.toIntArray()).toSet()
            synchronized(waiting) { waiting += wanted }
            turn.withLock {
                val next = synchronized(waiting) { waiting.toSet().also { waiting.clear() } }
                if (next.isNotEmpty() || ids == null) draw(app, manager, next)
            }
        }
    }

    /** Waits for everything requested so far. A background worker may be frozen as soon as it returns. */
    suspend fun finish() = scope.coroutineContext.job.children.toList().joinAll()

    private fun draw(context: Context, manager: AppWidgetManager, ids: Set<Int>) {
        val reading = Reading(Snapshot.read(context.filesDir), Instant.now(), Clock.of(context))
        val painter = WidgetPainter(context, reading)
        val placed = manager.placed(context)
        for ((id, kind) in placed) {
            if (id !in ids) continue
            val sizes = sizes(manager.getAppWidgetOptions(id), manager.getAppWidgetInfo(id) ?: continue, context)
            manager.updateAppWidget(id, painter.views(kind, sizes))
        }
        wakeAt(context, reading.nextChange.takeIf { placed.isNotEmpty() })
    }

    private fun AppWidgetManager.placed(context: Context): Map<Int, WidgetKind> =
        WidgetKind.entries.flatMap { kind -> getAppWidgetIds(kind.component(context)).map { it to kind } }.toMap()

    /** Every size the launcher may show the widget in: upright and sideways, folded and open. */
    private fun sizes(options: Bundle, info: AppWidgetProviderInfo, context: Context): List<SizeF> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            if (!sizes.isNullOrEmpty()) return sizes.distinct().take(MOST_SIZES)
        }
        fun size(width: String, height: String) = SizeF(options.getInt(width).toFloat(), options.getInt(height).toFloat())
        val sizes = listOf(
            size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
            size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
        ).filter { it.width > 0 && it.height > 0 }.distinct()
        // Some launchers say nothing before the first resize.
        val density = context.resources.displayMetrics.density
        return sizes.ifEmpty { listOf(SizeF(info.minWidth / density, info.minHeight / density)) }
    }

    /** RemoteViews holds at most 16 sizes; launchers ask for two, or four on a foldable. */
    private const val MOST_SIZES = 8

    /** Data gets older without anyone telling us. The alarm is inexact and waits for the phone to wake up by itself. */
    private fun wakeAt(context: Context, time: Instant?) {
        val alarms = context.getSystemService<AlarmManager>() ?: return
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, WidgetRefreshReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (time == null) alarms.cancel(intent) else alarms.setWindow(AlarmManager.RTC, time.toEpochMilli(), WINDOW.toMillis(), intent)
    }

    /** The shortest window Android grants. */
    private val WINDOW: Duration = Duration.ofMinutes(10)
}

/** Midnight, data that has become old, or a new time zone, clock or language. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    @SuppressLint("UnsafeProtectedBroadcastReceiver") // Not exported, and drawing once more does no harm.
    override fun onReceive(context: Context, intent: Intent) = redraw(context)
}

/** Keeps the process alive until the widgets are drawn. */
internal fun BroadcastReceiver.redraw(context: Context, ids: IntArray? = null) {
    val result = goAsync()
    WidgetUpdates.request(context, ids).invokeOnCompletion { result?.finish() }
}

package com.hussainn7.equilibrium.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import com.hussainn7.equilibrium.widget.face.BalanceSmall
import com.hussainn7.equilibrium.widget.face.BalanceStrip
import com.hussainn7.equilibrium.widget.face.BalanceWide
import com.hussainn7.equilibrium.widget.face.Face
import com.hussainn7.equilibrium.widget.face.SleepFace
import com.hussainn7.equilibrium.widget.face.WeekFace

/** What the launcher tells us about widgets. Drawing happens in the background, see [WidgetUpdates]. */
abstract class InstrumentWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        redraw(context, intArrayOf(id))

    /** The last of its kind is gone. Without any widget left, the next update is called off. */
    override fun onDisabled(context: Context) = redraw(context)
}

class BalanceWidget : InstrumentWidget()
class BalanceWideWidget : InstrumentWidget()
class BalanceStripWidget : InstrumentWidget()
class SleepWidget : InstrumentWidget()
class WeekWidget : InstrumentWidget()

/** The entries in the widget picker. The three for Balance start at different sizes and turn into each other when resized. */
enum class WidgetKind(private val provider: Class<out InstrumentWidget>, val link: String) {
    BALANCE(BalanceWidget::class.java, "today"),
    BALANCE_WIDE(BalanceWideWidget::class.java, "today"),
    BALANCE_STRIP(BalanceStripWidget::class.java, "today"),
    SLEEP(SleepWidget::class.java, "sleep"),
    WEEK(WeekWidget::class.java, "today"),
    ;

    fun component(context: Context) = ComponentName(context, provider)

    fun face(reading: Reading, size: SizeF): Face = when (this) {
        SLEEP -> SleepFace(reading)
        WEEK -> WeekFace(reading)
        else -> when {
            size.height < 110 -> BalanceStrip(reading)
            size.width < 235 -> BalanceSmall(reading)
            else -> BalanceWide(reading)
        }
    }

    fun spoken(reading: Reading): String = when (this) {
        SLEEP -> reading.spokenSleep
        WEEK -> reading.spokenWeek
        else -> reading.spokenBalance
    }
}

package com.hussainn7.equilibrium.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.util.SizeF
import androidx.core.content.ContextCompat
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.hussainn7.equilibrium.R
import com.hussainn7.equilibrium.core.data.DemoData
import com.hussainn7.equilibrium.core.data.Snapshot
import com.hussainn7.equilibrium.core.engine.BalanceState
import com.hussainn7.equilibrium.core.engine.BalanceState.BALANCED
import com.hussainn7.equilibrium.core.engine.BalanceState.OVER
import com.hussainn7.equilibrium.core.engine.BalanceState.ROOM
import com.hussainn7.equilibrium.core.model.DayKey
import com.hussainn7.equilibrium.core.model.Night
import com.hussainn7.equilibrium.ui.design.Palette
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.concurrent.thread

/**
 * Shows widgets in states that are hard to wait for. A fresh start of the app puts the real state back.
 *
 * `-e state <name>` writes that snapshot for the widgets on the home screen.
 * `-e sheet <name>` draws every widget in many sizes into files/lab instead.
 * `-e icons all` draws the app icon there in the shapes launchers cut it to.
 * `-e previews all` draws the pictures for the widget picker there; they are kept in res as WebP.
 */
class WidgetLab : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.getStringExtra("state")?.let { state ->
            val snapshot = snapshot(state, Instant.now())
            if (snapshot == null) File(context.filesDir, Snapshot.FILE_NAME).delete() else snapshot.write(context.filesDir)
            redraw(context)
        }
        intent.getStringExtra("sheet")?.let { state -> draw { sheet(context, state) } }
        if (intent.hasExtra("previews")) draw { previews(context) }
        if (intent.hasExtra("icons")) draw { icons(context) }
    }

    private fun draw(pictures: () -> Unit) {
        val result = goAsync()
        thread {
            pictures()
            result.finish()
        }
    }

    private fun sheet(context: Context, state: String) {
        val now = today(LocalTime.of(9, 0))
        val reading = Reading(snapshot(state, now), now, Clock.of(context))
        val painter = WidgetPainter(context, reading)
        for ((kind, sizes) in sizes) for (size in sizes) for (palette in listOf(Palette.Light, Palette.Dark)) {
            val name = "$state-${kind.name.lowercase()}-${size.width.toInt()}x${size.height.toInt()}-${if (palette.isDark) "dark" else "light"}.png"
            painter.picture(kind.face(reading, size), size, palette).save(context, name)
        }
    }

    private fun previews(context: Context) {
        val fine = context.createConfigurationContext(Configuration().apply { densityDpi = 560 })
        val now = today(LocalTime.of(7, 14))
        val reading = Reading(snapshot("morning", now), now, Clock.of(fine))
        val painter = WidgetPainter(fine, reading)
        val sizes = mapOf(
            WidgetKind.BALANCE to SizeF(174f, 200f), WidgetKind.SLEEP to SizeF(174f, 200f), WidgetKind.BALANCE_WIDE to SizeF(366f, 200f),
            WidgetKind.BALANCE_STRIP to SizeF(366f, 95f), WidgetKind.WEEK to SizeF(366f, 330f),
        )
        for ((kind, size) in sizes) for (palette in listOf(Palette.Light, Palette.Dark)) {
            val name = "preview_${kind.name.lowercase()}-${if (palette.isDark) "dark" else "light"}.png"
            painter.picture(kind.face(reading, size), size, palette).withRoundCorners(24 * 3.5f).save(context, name)
        }
    }

    /** Circle, squircle and rounded square; light, dark and themed. */
    private fun icons(context: Context) {
        val size = 432f
        val shapes = mapOf(
            "circle" to Path().apply { addOval(0f, 0f, size, size, Path.Direction.CW) },
            "squircle" to PathParser.createPathFromPathData("M216,0C54,0 0,54 0,216S54,432 216,432 432,378 432,216 378,0 216,0Z"),
            "square" to Path().apply { addRoundRect(0f, 0f, size, size, size * 0.18f, size * 0.18f, Path.Direction.CW) },
        )
        val light = ContextCompat.getDrawable(context, R.mipmap.ic_launcher) as AdaptiveIconDrawable
        val dark = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_dark) as AdaptiveIconDrawable
        val themed = ContextCompat.getDrawable(context, R.drawable.icon_themed)!!.apply { setTint(0xFF16375C.toInt()) }
        val looks = mapOf(
            "light" to listOf(light.background, light.foreground), "dark" to listOf(dark.background, dark.foreground),
            "themed" to listOf(0xFFD3E4FF.toInt().toDrawable(), themed),
        )
        for ((shape, path) in shapes) for ((look, layers) in looks) {
            createBitmap(size.toInt(), size.toInt()).applyCanvas {
                clipPath(path)
                // Launchers show the middle 72 of 108 dp.
                val hidden = (size / 4).toInt()
                for (layer in layers) layer.apply { setBounds(-hidden, -hidden, width + hidden, height + hidden) }.draw(this)
            }.save(context, "icon-$look-$shape.png")
        }
    }

    private fun today(time: LocalTime): Instant = DayKey.date(DayKey.today())!!.atTime(time).atZone(ZoneId.systemDefault()).toInstant()

    private fun Bitmap.withRoundCorners(radius: Float): Bitmap = createBitmap(width, height).applyCanvas {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(this@withRoundCorners, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
    }

    private fun Bitmap.save(context: Context, name: String) {
        val directory = File(context.filesDir, "lab").apply { mkdirs() }
        File(directory, name).outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Small phones, the Pixel launcher, tablets, and what comes from resizing. */
    private val sizes = mapOf(
        WidgetKind.BALANCE to listOf(SizeF(142f, 142f), SizeF(158f, 158f), SizeF(174f, 225f), SizeF(174f, 345f)),
        WidgetKind.BALANCE_WIDE to listOf(SizeF(270f, 145f), SizeF(270f, 225f), SizeF(338f, 158f), SizeF(366f, 225f), SizeF(480f, 200f), SizeF(366f, 345f)),
        WidgetKind.BALANCE_STRIP to listOf(SizeF(215f, 80f), SizeF(272f, 70f), SizeF(338f, 74f), SizeF(366f, 105f), SizeF(480f, 95f)),
        WidgetKind.SLEEP to listOf(SizeF(142f, 142f), SizeF(158f, 158f), SizeF(174f, 225f), SizeF(270f, 225f), SizeF(366f, 225f)),
        WidgetKind.WEEK to listOf(SizeF(272f, 210f), SizeF(338f, 354f), SizeF(366f, 225f), SizeF(366f, 345f), SizeF(366f, 465f)),
    )

    /** The day from the design, and what can become of it. */
    private fun snapshot(state: String, now: Instant): Snapshot? {
        val zone = ZoneId.systemDefault()
        val today = DayKey.of(now, zone)
        val morning = morning(today, now, zone)
        return when (state) {
            "none" -> null
            "demo" -> morning.copy(isDemo = true)
            "evening" -> morning.copy(
                recovery = 34, load = 62.0, targetLow = 20.0, targetHigh = 38.0, state = OVER, headline = "That was a lot", sleptMinutes = 350.0,
            )
            "balanced" -> morning.copy(load = 47.0, state = BALANCED, headline = "In balance")
            "stale" -> morning.copy(updatedAt = now - Duration.ofHours(7))
            "earlier" -> morning(DayKey.addDays(today, -1), now, zone).copy(updatedAt = now - Duration.ofHours(26))
            "learning" -> morning.copy(learningNight = 3, headline = "Learning your usual")
            "nonight" -> morning.copy(
                recovery = null, state = BalanceState.UNKNOWN, sleptMinutes = null, needMinutes = null, night = null, nextNeedMinutes = null,
                headline = "Waiting for last night",
            )
            "words" -> morning.copy(hidesScores = true)
            "unusual" -> morning.copy(recovery = 41, headline = "Not your usual night", targetLow = 5.0, targetHigh = 12.0, load = 100.0, state = OVER)
            else -> morning
        }
    }

    private fun morning(today: String, now: Instant, zone: ZoneId): Snapshot {
        val date = DayKey.date(today)!!
        val bed = date.minusDays(1).atTime(23, 12).atZone(zone).toInstant()
        val wake = date.atTime(LocalTime.of(7, 4)).atZone(zone).toInstant()
        val track = DemoData.generate(now = now).days.values.mapNotNull { it.mainSleep }.last().let(Night::of).track
        val loads = listOf(66.0, 78.0, 12.0, 70.0, 35.0, 50.0, 12.0)
        val lows = listOf(42.0, 30.0, 34.0, 40.0, 35.0, 43.0, 40.0)
        val states = listOf(OVER, OVER, ROOM, OVER, BALANCED, BALANCED, ROOM)
        return Snapshot(
            date = today, updatedAt = now - Duration.ofMinutes(4), recovery = 78, load = 12.0, targetLow = 40.0, targetHigh = 58.0,
            typicalLoad = 36.0, state = ROOM, sleptMinutes = 460.0, needMinutes = 456.0, headline = "Room to push",
            night = Night(bed, wake, track), nextNeedMinutes = 485.0,
            week = DayKey.last(7, today).mapIndexed { i, key ->
                Snapshot.Point(key, load = loads[i], low = lows[i], high = lows[i] + 18, state = states[i])
            },
            isDemo = false,
        )
    }
}

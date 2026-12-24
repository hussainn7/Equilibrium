package com.hussainn7.equilibrium.widget.face

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import com.hussainn7.equilibrium.ui.design.duration
import com.hussainn7.equilibrium.ui.design.nightRuler
import com.hussainn7.equilibrium.widget.Reading
import com.hussainn7.equilibrium.widget.face.Board.Companion.MARGIN

/** How long, whether that was enough, and the night as a ruler between bed and wake. */
class SleepFace(private val reading: Reading) : Face {
    override fun zoom(width: Float, height: Float) = minOf(width / 158, height / 158).coerceIn(0.8f, 1.35f)

    override fun draw(board: Board) = with(board) {
        housing()
        val space = width - 2 * MARGIN
        // Height to spare goes to the words first, then to the ruler.
        val zoom = (height / 170).coerceIn(1f, 1.2f)
        val slept = reading.slept
        val bottom: Float
        if (slept == null) {
            val verdict = pen.fit(reading.sleepVerdict, 19 * zoom, 600, colors.ink, space, height * 0.5f, maxLines = 2)
            verdict.under(MARGIN, 20f)
            bottom = 20 + verdict.height
        } else {
            val hours = pen.fit(duration(slept, 0.56), 28 * zoom, 550, colors.ink, space, height * 0.25f)
            hours.under(MARGIN, 19f)
            // Beside the hours when there is room, under them when there is not.
            val beside = pen.write(reading.sleepVerdict, 15 * zoom, 500, colors.ink2)
            if (hours.width + 14 + beside.width <= space) {
                beside.under(width - MARGIN - beside.width, 19 + hours.height - beside.height)
                bottom = 19 + hours.height
            } else {
                val under = pen.fit(reading.sleepVerdict, 14 * zoom, 500, colors.ink2, space)
                under.under(MARGIN, 19 + hours.height + 10)
                bottom = 19 + hours.height + 10 + under.height
            }
        }

        val foot = height - 17
        val night = reading.night
        val times = reading.bedAndWake
        if (night == null || times == null) {
            val time = pen.fit(reading.time, 13f, 500, colors.ink2, space)
            time.under(MARGIN, foot - time.height)
            // An empty ruler: this is where the night will stand.
            val line = crisp((bottom + foot - time.height) / 2)
            scope.drawRect(colors.tick, Offset(MARGIN, line), Size(space, 1.5f))
            return@with
        }
        val bed = pen.fit(times.first, 13f, 500, colors.ink2, space / 2 - 4)
        val wake = pen.fit(times.second, 13f, 500, colors.ink2, space / 2 - 4)
        bed.under(MARGIN, foot - bed.height)
        wake.under(width - MARGIN - wake.width, foot - wake.height)

        // The ruler takes the height between the words and the times. 12 + 55 units: awake above, deep below.
        val room = foot - bed.height - bottom - 20
        val scale = (room / 67).coerceIn(0.4f, 1.6f)
        val top = crisp(bottom + 10 + (room - 67 * scale) / 2)
        scope.translate(MARGIN, top) { nightRuler(night, colors, space, scale, pitch = 3.1f) }
    }
}

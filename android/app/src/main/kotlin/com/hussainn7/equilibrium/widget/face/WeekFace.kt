package com.hussainn7.equilibrium.widget.face

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.translate
import com.hussainn7.equilibrium.ui.design.VialSize
import com.hussainn7.equilibrium.ui.design.staticVial
import com.hussainn7.equilibrium.widget.Reading
import com.hussainn7.equilibrium.widget.face.Board.Companion.MARGIN
import com.hussainn7.equilibrium.widget.face.Board.Companion.grooveHeight

/** Today's vial over the last seven days. Lower widgets show the days alone. */
class WeekFace(private val reading: Reading) : Face {
    override fun zoom(width: Float, height: Float) = minOf(width / 320, height / if (height < 290) 215f else 345f).coerceIn(0.8f, 1.3f)

    override fun draw(board: Board) = with(board) {
        housing()
        val hasVial = height > 300 || !reading.isConnected
        val header = if (hasVial) 48f else 40f
        verdictAndTime(reading, if (hasVial) 21f else 18f, header * 0.55f, header - 14)
        if (!reading.isConnected) {
            grooveAndVial(reading, VialSize.MEDIUM, crisp((height - 53) / 2))
            return@with
        }
        var top = header
        if (hasVial) {
            grooveAndVial(reading, VialSize.MEDIUM, crisp(header))
            top += grooveHeight(VialSize.MEDIUM) + 16
        }
        val hasFooter = height > 250
        days(top, height - if (hasFooter) 38f else 10f)
        if (hasFooter) {
            val footer = pen.fit(reading.footer, 14f, 500, colors.ink2, width - 2 * MARGIN)
            footer.under(MARGIN, height - 16 - footer.height)
        }
    }

    private fun Board.days(top: Float, bottom: Float) {
        val row = (bottom - top) / reading.week.size
        class Words(day: Reading.Day) {
            private val weight = if (day.isToday) 650 else 500
            val name = pen.fit(day.name, 14f, weight, colors.ink, width * 0.2f, row * 0.55f)
            val word = pen.fit(day.word, 14f, weight, if (day.isToday) colors.ink else colors.ink2, width * 0.3f, row * 0.55f)
        }

        val words = reading.week.map(::Words)
        val left = MARGIN + words.maxOf { it.name.width } + 10
        val right = width - MARGIN - words.maxOf { it.word.width } - 12
        // A typical day sits in the middle of every row.
        val middle = (left + right) / 2
        scope.drawLine(
            colors.ink, Offset(middle, top), Offset(middle, bottom), 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f, 3f)),
        )
        reading.week.forEachIndexed { i, day ->
            val y = top + (i + 0.5f) * row
            words[i].name.at(MARGIN, y)
            scope.translate(left, crisp(y - 11)) { staticVial(day.vial, VialSize.ROW, colors, right - left) }
            words[i].word.endingAt(width - MARGIN, y)
        }
    }
}

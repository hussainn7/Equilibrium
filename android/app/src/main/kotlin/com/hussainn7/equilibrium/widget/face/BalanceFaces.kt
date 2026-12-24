package com.hussainn7.equilibrium.widget.face

import androidx.compose.ui.text.AnnotatedString
import com.hussainn7.equilibrium.ui.design.VialSize
import com.hussainn7.equilibrium.ui.design.duration
import com.hussainn7.equilibrium.widget.Reading
import com.hussainn7.equilibrium.widget.face.Board.Companion.MARGIN
import com.hussainn7.equilibrium.widget.face.Board.Companion.grooveHeight

/** Verdict, vial, range and time. */
class BalanceSmall(private val reading: Reading) : Face {
    override fun zoom(width: Float, height: Float) = minOf(width / 158, height / 158).coerceIn(0.8f, 1.35f)

    override fun draw(board: Board) = with(board) {
        housing()
        // Height to spare makes the vial larger before it opens gaps.
        val zoom = (height / 185).coerceIn(1f, 1.4f)
        val groove = grooveHeight(VialSize.SMALL) * zoom
        val top = crisp((height - groove) * 0.47f)
        val space = width - 2 * MARGIN
        pen.fit(reading.headline, 19 * zoom, 600, colors.ink, space, top - 16, maxLines = 2).at(MARGIN, top * 0.53f)
        grooveAndVial(reading, VialSize.SMALL, top, zoom)

        val middle = (top + groove + height) / 2 + 1
        val gap = if (reading.range.isEmpty()) 0f else 8f
        // Both shrink together, so neither looks like an afterthought.
        val wanted = pen.write(reading.range, 15f, 600, colors.ink).width + gap + pen.write(reading.time, 13f, 500, colors.ink2).width
        val size = (space / wanted).coerceAtMost(1f)
        pen.write(reading.range, 15 * size, 600, colors.ink).at(MARGIN, middle)
        val time = pen.write(reading.time, 13 * size, 500, colors.ink2)
        if (gap == 0f) time.at(MARGIN, middle) else time.endingAt(width - MARGIN, middle)
    }
}

/** Verdict and time, the vial from edge to edge, and the three values. */
class BalanceWide(private val reading: Reading) : Face {
    override val hasValues get() = reading.isConnected

    override fun zoom(width: Float, height: Float) = minOf(width / 300, height / 160).coerceIn(0.85f, 1.35f)

    override fun draw(board: Board) = with(board) {
        housing()
        val zoom = (height / 185).coerceIn(1f, 1.5f)
        val groove = grooveHeight(VialSize.MEDIUM) * zoom
        val top = crisp((height - groove) * if (hasValues) 0.44f else 0.5f)
        verdictAndTime(reading, 21 * zoom.coerceAtMost(1.2f), top * 0.53f, top - 12)
        grooveAndVial(reading, VialSize.MEDIUM, top, zoom)
        if (hasValues) values((top + groove + 8 + height) / 2, isTall = height - top - groove > 74)
    }

    private fun Board.values(middle: Float, isTall: Boolean) {
        class Value(name: String, value: AnnotatedString, scale: Float) {
            val name = pen.write(name, (if (isTall) 13f else 14f) * scale, 500, colors.ink2)
            val value = pen.write(value, (if (isTall) 22f else 17f) * scale, 600, colors.ink)
            val width = if (isTall) maxOf(this.name.width, this.value.width) else this.name.width + 6 + this.value.width
        }

        fun values(scale: Float) = listOf(
            Value("Recovery", AnnotatedString(reading.recovery), scale),
            Value("Sleep", reading.slept?.let { duration(it, 0.6) } ?: AnnotatedString(Reading.NOTHING), scale),
            Value("Load", AnnotatedString(reading.load), scale),
        )

        val space = width - 2 * MARGIN
        val wanted = values(1f).sumOf { it.width.toDouble() }.toFloat() + 2 * 12
        val values = values((space / wanted).coerceAtMost(1f))
        val gap = (space - values.sumOf { it.width.toDouble() }.toFloat()) / 2
        var left = MARGIN
        for (value in values) {
            if (isTall) {
                value.name.at(left, middle - 14)
                value.value.at(left, middle + 11)
            } else {
                // One baseline for both sizes.
                val foot = middle + value.value.height / 2
                value.name.at(left, foot - value.name.height / 2)
                value.value.at(left + value.name.width + 6, middle)
            }
            left += value.width + gap
        }
    }
}

/** One row high: the verdict beside the vial. */
class BalanceStrip(private val reading: Reading) : Face {
    override fun zoom(width: Float, height: Float) = (height / 84).coerceIn(0.75f, 1.25f)

    override fun draw(board: Board) = with(board) {
        housing()
        val left = 18f
        val space = width * 0.4f - left
        val verdict = pen.fit(reading.headline, 18f, 600, colors.ink, space, height * 0.42f, maxLines = 2)
        val note = pen.fit(listOf(reading.range, reading.time).filter { it.isNotEmpty() }.joinToString("  "), 13f, 500, colors.ink2, space)
        val gap = if (reading.time.isEmpty()) 0f else 9f
        val block = verdict.height + if (gap == 0f) 0f else gap + note.height
        val top = (height - block) / 2
        verdict.under(left, top)
        if (gap > 0) note.under(left, top + verdict.height + gap)

        val start = left + space + 14
        vial(reading, VialSize.SMALL, start, crisp((height - 58) / 2), width - start - 14)
    }
}

/** "Room to push" on the left, "07:10" on the right. */
internal fun Board.verdictAndTime(reading: Reading, size: Float, middle: Float, maxHeight: Float) {
    val time = pen.fit(reading.time, 14f, 500, colors.ink2, width * 0.4f)
    val space = width - 2 * MARGIN - if (reading.time.isEmpty()) 0f else time.width + 12
    val verdict = pen.fit(reading.headline, size, 600, colors.ink, space, maxHeight)
    verdict.at(MARGIN, middle)
    time.endingAt(width - MARGIN, middle + (verdict.height - time.height) / 2)
}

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
        pen.fit(reading.headline, 19 * zoom, 600, colors.ink, space, minOf(top - 16, top * 0.66f), maxLines = 2).at(MARGIN, top * 0.53f)
        grooveAndVial(reading, VialSize.SMALL, top, zoom)

        val middle = (top + groove + height) / 2 + 1
        val (range, time) = rangeAndTime(reading, 15 * zoom, 13 * zoom, space)
        range.at(MARGIN, middle)
        if (reading.range.isEmpty()) time.at(MARGIN, middle) else time.endingAt(width - MARGIN, middle + (range.height - time.height) / 2)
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
        if (hasValues) values((top + groove + 8 + height) / 2, isTall = height - top - groove > 68)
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

/** One row high: the words, and the vial beside them. */
class BalanceStrip(private val reading: Reading) : Face {
    override fun zoom(width: Float, height: Float) = (height / 84).coerceIn(0.75f, 1.25f)

    override fun draw(board: Board) = with(board) {
        housing()
        val left = 18f
        val most = width * 0.46f - left
        val verdict = pen.fit(reading.headline, 18f, 600, colors.ink, most, height * 0.37f, maxLines = 2)
        val (range, time) = rangeAndTime(reading, 14f, 13f, most)
        val hasNote = reading.time.isNotEmpty()
        val note = maxOf(range.height, time.height)
        val top = (height - verdict.height - if (hasNote) 10 + note else 0f) / 2
        verdict.under(left, top)
        val foot = top + verdict.height + 10 + note
        range.under(left, foot - range.height)
        val timeLeft = left + if (reading.range.isEmpty()) 0f else range.width + GAP
        if (hasNote) time.under(timeLeft, foot - time.height)

        // The vial takes everything the words leave.
        val start = maxOf(left + verdict.width, timeLeft + time.width) + 14
        vialOf(reading, VialSize.SMALL, start, crisp((height - 58) / 2), width - start - 14)
    }
}

/** Space between the range and the time, at least. */
private const val GAP = 10f

/** Both shrink together, so neither looks like an afterthought. */
private fun Board.rangeAndTime(reading: Reading, rangeSize: Float, timeSize: Float, space: Float): Pair<Lettering, Lettering> {
    fun write(scale: Float) =
        pen.write(reading.range, rangeSize * scale, 600, colors.ink) to pen.write(reading.time, timeSize * scale, 500, colors.ink2)

    val (range, time) = write(1f)
    val scale = (space - GAP) / (range.width + time.width).coerceAtLeast(1f)
    return if (scale >= 1) range to time else write(scale)
}

/** "Room to push" on the left, "07:10" on the right. */
internal fun Board.verdictAndTime(reading: Reading, size: Float, middle: Float, maxHeight: Float) {
    val time = pen.fit(reading.time, 14f, 500, colors.ink2, width * 0.4f)
    val space = width - 2 * MARGIN - if (reading.time.isEmpty()) 0f else time.width + 12
    val verdict = pen.fit(reading.headline, size, 600, colors.ink, space, maxHeight)
    verdict.at(MARGIN, middle)
    time.endingAt(width - MARGIN, middle + (verdict.height - time.height) / 2)
}

package com.hussainn7.equilibrium.ui.today.day

import androidx.compose.runtime.Immutable

/** The parts of Today that people can move and hide. The verdict and the vial always stay. */
enum class TodayPart(val id: String, val title: String) {
    VITALS("vitals", "Vitals"),
    HEART("heart", "Today so far"),
    NIGHT("night", "Last night"),
    WEEK("week", "This week"),
    QUESTION("question", "Evening question"),
    ASK("ask", "Ask about today"),
}

/** Order and visibility, stored as "vitals heart -night": a minus hides a part. */
@Immutable
data class TodayLayout(val items: List<Item> = TodayPart.entries.map { Item(it) }) {
    data class Item(val part: TodayPart, val isShown: Boolean = true)

    val shown: List<TodayPart> get() = items.filter { it.isShown }.map { it.part }

    val stored: String get() = items.joinToString(" ") { (if (it.isShown) "" else "-") + it.part.id }

    fun toggled(part: TodayPart): TodayLayout = TodayLayout(items.map { if (it.part == part) it.copy(isShown = !it.isShown) else it })

    /** Puts a part at another place; the others close up. */
    fun moved(part: TodayPart, to: Int): TodayLayout {
        val item = items.first { it.part == part }
        return TodayLayout((items - item).toMutableList().apply { add(to.coerceIn(0, size), item) })
    }

    companion object {
        fun of(stored: String): TodayLayout {
            val known = stored.split(" ").mapNotNull { word ->
                TodayPart.entries.firstOrNull { it.id == word.removePrefix("-") }?.let { Item(it, isShown = !word.startsWith("-")) }
            }.distinctBy { it.part }
            // Parts added in a later version join at the end.
            return TodayLayout(known + TodayLayout().items.filter { item -> known.none { it.part == item.part } })
        }
    }
}

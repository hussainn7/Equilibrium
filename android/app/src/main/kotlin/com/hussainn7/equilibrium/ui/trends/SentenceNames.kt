package com.hussainn7.equilibrium.ui.trends

import com.hussainn7.equilibrium.core.model.DayKey
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

// Names inside a sentence are in the language of the sentence, whatever the phone speaks.

/** "Saturday". */
internal val DayOfWeek.word: String get() = getDisplayName(TextStyle.FULL_STANDALONE, Locale.ENGLISH)

/** "September", for a day in it. */
internal fun monthWord(day: String): String? = DayKey.date(day)?.month?.getDisplayName(TextStyle.FULL_STANDALONE, Locale.ENGLISH)

package com.hussainn7.equilibrium.data

import java.time.Instant

/** The time everywhere in the app. Debug builds can move it, to look at mornings and evenings. */
object AppClock {
    @Volatile
    var source: () -> Instant = Instant::now

    fun now(): Instant = source()
}

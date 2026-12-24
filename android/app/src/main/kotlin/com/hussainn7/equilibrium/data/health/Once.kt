package com.hussainn7.equilibrium.data.health

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Loads a value the first time it is asked for. A failed load is tried again by the next caller. */
internal class Once<T : Any>(private val load: suspend () -> T) {
    private val lock = Mutex()
    private var value: T? = null

    suspend fun get(): T = lock.withLock { value ?: load().also { value = it } }
}

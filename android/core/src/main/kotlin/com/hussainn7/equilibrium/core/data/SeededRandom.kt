package com.hussainn7.equilibrium.core.data

/** xorshift64, so the demo looks the same on every run and on every platform. */
internal class SeededRandom(seed: ULong) {
    private var state = if (seed == 0uL) 0x9E37_79B9_7F4A_7C15uL else seed

    fun next(): ULong {
        state = state xor (state shl 13)
        state = state xor (state shr 7)
        state = state xor (state shl 17)
        return state
    }

    /** Uniform in [low, high). Written out so it matches Swift bit for bit. */
    fun double(low: Double, high: Double): Double =
        low + (next() shr 11).toDouble() / (1L shl 53).toDouble() * (high - low)

    fun chance(p: Double): Boolean = double(0.0, 1.0) < p
}

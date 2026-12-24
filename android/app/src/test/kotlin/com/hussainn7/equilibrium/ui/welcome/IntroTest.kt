package com.hussainn7.equilibrium.ui.welcome

import com.hussainn7.equilibrium.ui.design.BalanceScale
import kotlin.test.Test
import kotlin.test.assertEquals

class IntroTest {
    @Test
    fun `a bad night turns the right amount into too much`() {
        assertEquals(Place.INSIDE, introPlace(49.0, sleptWell = true))
        assertEquals(Place.ABOVE, introPlace(49.0, sleptWell = false))
        assertEquals(Place.BELOW, introPlace(20.0, sleptWell = true))
        assertEquals(Place.INSIDE, introPlace(20.0, sleptWell = false))
        assertEquals(Place.BELOW_TIRED, introPlace(6.0, sleptWell = false))
    }

    @Test
    fun `a finger finds the load that is drawn under it`() {
        for (typical in listOf(10.0, 36.0, 70.0)) {
            val scale = BalanceScale(typical)
            for (load in 0..100 step 5) assertEquals(load.toDouble(), scale.load(scale.position(load.toDouble())), 0.01)
            assertEquals(0.0, scale.load(-0.4f))
            assertEquals(100.0, scale.load(1.7f))
        }
    }
}

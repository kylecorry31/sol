package com.kylecorry.sol.science.astronomy.locators

import com.kylecorry.sol.science.astronomy.units.UniversalTime
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

internal class MoonTest {

    val moon = Moon()

    @Test
    fun getAngularDiameter() {
        // JPL Horizons from 0, 0, which uses a slightly smaller moon
        val diameter = moon.getAngularDiameter(UniversalTime.of(2015, 2, 15, 0, 0))
        Assertions.assertEquals(0.528905, diameter, 0.0002)
    }

}
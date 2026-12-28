package com.kylecorry.sol.science.astronomy.locators

import com.kylecorry.sol.science.astronomy.units.UniversalTime
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

internal class MoonTest {

    val moon = Moon()

    @Test
    fun getAngularDiameter() {
        // JPL Horizons from 0, 0, which uses a slightly smaller moon
        val diameter = moon.getAngularDiameter(UniversalTime.of(2015, 2, 15, 0, 0))
        Assertions.assertEquals(0.528905, diameter, 0.0002)
    }

    @ParameterizedTest
    @CsvSource(
        // JPL Horizons
        "2024-04-08T18:16:24.900, 7.894281945, 17.730839410, 359801.9",
        "2024-10-02T18:45:04.260, -4.259857024, 189.093034478, 406514.5",
        "2026-08-12T17:45:27.170, 15.618224619, 142.817588424, 366973.1"
    )
    fun getPosition(time: String, declination: Double, rightAscension: Double, distance: Float) {
        val ut = UniversalTime.parse(time)
        val coordinates = moon.getCoordinates(ut)
        Assertions.assertEquals(declination, coordinates.declination, 0.002)
        Assertions.assertEquals(rightAscension, coordinates.rightAscension, 0.002)
        Assertions.assertEquals(distance, moon.getDistance(ut).value, 50f)
    }

}

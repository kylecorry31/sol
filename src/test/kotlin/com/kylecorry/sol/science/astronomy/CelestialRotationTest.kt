package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.trigonometry.Trigonometry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Duration

class CelestialRotationTest {

    @ParameterizedTest
    @CsvSource(
        // On the equator, an object which is due east moves straight up and over to the west
        "0, 90, 0, 0, 90, 0",
        "0, 90, 0, 3, 90, 45",
        "0, 90, 0, 9, 270, 45",
        "0, 270, 45, -6, 90, 45",
        // The celestial pole doesn't move
        "42, 0, 42, 5, 0, 42",
        "-42, 180, 42, 5, 180, 42",
        // At the poles, objects stay at the same altitude
        "90, 10, 30, 6, 100, 30",
        "-90, 100, 30, 6, 10, 30"
    )
    fun rotate(
        latitude: Double,
        azimuth: Float,
        altitude: Float,
        siderealHours: Double,
        expectedAzimuth: Float,
        expectedAltitude: Float
    ) {
        val duration = Duration.ofMillis((siderealHours / 24 * SIDEREAL_DAY_MILLIS).toLong())
        val rotated = CelestialRotation(latitude, duration)
            .rotate(Trigonometry.toEastNorthUpVector(azimuth, altitude, 1f))

        assertEquals(expectedAltitude, rotated.altitude, 0.05f)
        assertEquals(0f, rotated.azimuth.value.deltaTo(expectedAzimuth), 0.05f)
    }

    private fun Float.deltaTo(other: Float): Float {
        return Trigonometry.deltaAngle(this, other)
    }

    companion object {
        private const val SIDEREAL_DAY_MILLIS = 86164090.5
    }
}

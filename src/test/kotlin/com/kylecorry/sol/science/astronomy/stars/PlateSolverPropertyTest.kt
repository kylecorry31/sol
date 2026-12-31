package com.kylecorry.sol.science.astronomy.stars

import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyLong
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.assume
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.science.astronomy.Astronomy
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.tests.anyCoordinate
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * Identifying stars from their altitudes and azimuths.
 * Generated: exact readings of the brightest stars from anywhere on Earth during 2026, with a compass that is off
 * by any amount.
 */
class PlateSolverPropertyTest {

    private data class Sky(val location: Coordinate, val time: ZonedDateTime, val compassError: Float) {

        // Up to 8 of the brightest stars, away from the horizon where refraction is least certain
        val stars = STAR_CATALOG
            .filter { it.magnitude <= 2f }
            .map { it to Astronomy.getStarPosition(it, time, location, true) }
            .filter { it.second.altitude > 15 }
            .sortedBy { it.first.magnitude }
            .take(8)

        val readings = stars.map { (_, position) ->
            CelestialObservation(Bearing.from(position.azimuth.value + compassError), position.altitude)
        }
    }

    // Each sky is slow to solve, so few are checked, which keeps the nightly run within its time limit
    private fun anySky() = anyValue(iterations = 5) {
        val start = Instant.parse("2026-01-01T00:00:00Z")
        val seconds = anyLong(0, 365L * 24 * 3600).value
        val time = ZonedDateTime.ofInstant(start.plusSeconds(seconds), ZoneOffset.UTC)
        Sky(anyCoordinate().value, time, anyFloat(0f, 360f).value)
    }

    // Skies with fewer than 5 bright stars are not checked, since too few match to be certain
    @Test
    fun `a compass error does not change which stars are identified`() {
        checkThat(anySky()).satisfies { sky ->
            assume(sky.stars.size >= 5)
            Astronomy.plateSolve(sky.readings, sky.time, sky.location)
                .map { it.reading to it.star } == sky.readings.zip(sky.stars.map { it.first })
        }
    }
}

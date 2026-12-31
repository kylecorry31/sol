package com.kylecorry.sol.science.astronomy.stars

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseFloat
import com.kylecorry.lynx.edgeCaseLong
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.science.astronomy.Astronomy
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.tests.coordinate
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.random.Random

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

    private fun Random.sky(): Sky {
        val start = Instant.parse("2026-01-01T00:00:00Z")
        val time = ZonedDateTime.ofInstant(start.plusSeconds(edgeCaseLong(0L..365L * 24 * 3600)), ZoneOffset.UTC)
        return Sky(coordinate(), time, edgeCaseFloat(0f, 360f))
    }

    // Skies with fewer than 5 bright stars are not checked, since too few match to be certain. Each sky is slow to
    // solve, so few are checked, which keeps the nightly run within its time limit.
    @Test
    fun `a compass error does not change which stars are identified`() {
        checkThat(everySample(5) { sky() }).satisfies { sky ->
            sky.stars.size < 5 || Astronomy.plateSolve(sky.readings, sky.time, sky.location)
                .map { it.reading to it.star } == sky.readings.zip(sky.stars.map { it.first })
        }
    }
}

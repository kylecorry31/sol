package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseDouble
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.science.geology.Geofence
import com.kylecorry.sol.tests.coordinate
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * Finding a location from its distances to known points.
 * Generated: a location up to 80 degrees of latitude, including on the antimeridian, and three points around it,
 * from about 300 m to 110 km away.
 */
class TrilaterationPropertyTest {

    private data class Case(val location: Coordinate, val points: List<Coordinate>, val spread: Double) {

        // Exact distances, measured the same way trilateration measures them: as an angle around the Earth
        val readings get() = points.map {
            Geofence(it, Distance.nauticalMiles(it.degreesBetween(location) * 60))
        }
    }

    // The points are spaced about 120 degrees apart, so they surround the location and only one answer fits
    private fun Random.case(): Case {
        // Degrees of arc
        val spread = listOf(0.01, 1.0).random(this)
        val location = coordinate(maxLatitude = 80.0)
        val points = listOf(0.0, 120.0, 240.0).map {
            val bearing = Bearing.from((it + edgeCaseDouble(-30.0, 30.0)).toFloat())
            location.plus(edgeCaseDouble(0.3, 1.0) * spread * METERS_PER_DEGREE, bearing)
        }
        return Case(location, points, spread)
    }

    // The answer must be within 5% of the spread of the points
    @Test
    fun `trilateration finds the point the distances were measured from`() {
        checkThat(everySample(500) { case() }).satisfies { case ->
            val result = Geography.trilaterate(case.readings).locations.singleOrNull()
            result != null && result.degreesBetween(case.location) <= case.spread * 0.05
        }
    }

    private companion object {
        const val METERS_PER_DEGREE = 111_195.0
    }
}

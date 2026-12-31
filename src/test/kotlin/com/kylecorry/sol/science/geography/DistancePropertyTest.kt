package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseDouble
import com.kylecorry.lynx.edgeCaseFloat
import com.kylecorry.lynx.everyPair
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.tests.coordinate
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.random.Random

/**
 * Distances and bearings between coordinates.
 * Generated: coordinates anywhere on Earth, and journeys of 100 m to 1,000 km starting below 70 degrees latitude.
 */
class DistancePropertyTest {

    private data class Journey(val start: Coordinate, val distance: Double, val bearing: Float) {
        val end get() = start.plus(distance, Bearing.from(bearing))
    }

    private fun Random.journey() =
        Journey(coordinate(70.0), edgeCaseDouble(100.0, 1_000_000.0), edgeCaseFloat(0f, 360f))

    private fun Random.pair() = coordinate() to coordinate()

    @Test
    fun `travelling a distance then measuring it gives the same distance`() {
        checkThat(everySample(500) { journey() }).satisfies { journey ->
            val measured = journey.start.distanceTo(journey.end, false)
            abs(measured - journey.distance) <= 1 + journey.distance * 1e-6
        }
    }

    @Test
    fun `travelling on a bearing then measuring it gives the same bearing`() {
        checkThat(everySample(500) { journey() }).satisfies { journey ->
            val direction = journey.start.bearingTo(journey.end, false).value
            abs((direction - journey.bearing).IEEErem(360f)) < 0.05f
        }
    }

    @Test
    fun `antipodes are halfway around the sphere`() {
        val halfway = Coordinate(0.0, 0.0).distanceTo(Coordinate(0.0, 180.0), false)
        checkThat(everyPair(-90..90, -180..0)).satisfies { latitude, longitude ->
            val start = Coordinate(latitude.toDouble(), longitude.toDouble())
            val antipode = Coordinate(-latitude.toDouble(), longitude + 180.0)
            abs(start.distanceTo(antipode, false) - halfway) < 10
        }
    }

    // The sphere is within 0.6% of the ellipsoid
    @Test
    fun `ellipsoid and sphere distances agree`() {
        checkThat(everySample(1000) { pair() }).satisfies { (a, b) ->
            val sphere = a.distanceTo(b, false)
            abs(a.distanceTo(b) - sphere) <= 1 + sphere * 0.006f
        }
    }

    @Test
    fun `distance is the same in both directions`() {
        checkThat(everySample(1000) { pair() }).satisfies { (a, b) ->
            abs(a.distanceTo(b) - b.distanceTo(a)) <= 1 + a.distanceTo(b, false) * 1e-6f
        }
    }

    @Test
    fun `a location is no distance from itself`() {
        checkThat(everySample(1000) { coordinate() }).satisfies { it.distanceTo(it) == 0f }
    }
}

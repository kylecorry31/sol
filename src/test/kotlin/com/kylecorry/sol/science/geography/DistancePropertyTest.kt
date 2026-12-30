package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeDouble
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.lynx.verifyForAll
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
        Journey(coordinate(70.0), edgeDouble(100.0, 1_000_000.0), edgeFloat(0f, 360f))

    private fun Random.pair() = coordinate() to coordinate()

    @Test
    fun `travelling a distance then measuring it gives the same distance`() {
        checkProperty(500, generate = { journey() }) { journey ->
            val measured = journey.start.distanceTo(journey.end, false)
            abs(measured - journey.distance) <= 1 + journey.distance * 1e-6
        }
    }

    @Test
    fun `travelling on a bearing then measuring it gives the same bearing`() {
        checkProperty(500, generate = { journey() }) { journey ->
            val direction = journey.start.bearingTo(journey.end, false).value
            abs((direction - journey.bearing).IEEErem(360f)) < 0.05f
        }
    }

    @Test
    fun `antipodes are halfway around the sphere`() {
        val halfway = Coordinate(0.0, 0.0).distanceTo(Coordinate(0.0, 180.0), false)
        verifyForAll(-90..90, -180..0) { latitude, longitude ->
            val start = Coordinate(latitude.toDouble(), longitude.toDouble())
            val antipode = Coordinate(-latitude.toDouble(), longitude + 180.0)
            abs(start.distanceTo(antipode, false) - halfway) < 10
        }
    }

    // The sphere is within 0.6% of the ellipsoid
    @Test
    fun `ellipsoid and sphere distances agree`() {
        checkProperty(1000, generate = { pair() }) { (a, b) ->
            val sphere = a.distanceTo(b, false)
            abs(a.distanceTo(b) - sphere) <= 1 + sphere * 0.006f
        }
    }

    @Test
    fun `distance is the same in both directions`() {
        checkProperty(1000, generate = { pair() }) { (a, b) ->
            abs(a.distanceTo(b) - b.distanceTo(a)) <= 1 + a.distanceTo(b, false) * 1e-6f
        }
    }

    @Test
    fun `a location is no distance from itself`() {
        checkProperty(1000, generate = { coordinate() }) { it.distanceTo(it) == 0f }
    }
}

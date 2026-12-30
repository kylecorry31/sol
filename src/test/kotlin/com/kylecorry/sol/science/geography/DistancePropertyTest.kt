package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeDouble
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.lynx.verifyForAll
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.random.Random

class DistancePropertyTest {

    private fun Random.coordinate(maxLatitude: Double = 90.0) =
        Coordinate(edgeDouble(-maxLatitude, maxLatitude), edgeDouble(-180.0, 180.0))

    @Test
    fun travellingThenMeasuringGivesTheSameDistanceAndBearing() {
        checkProperty(500, seed = 1, generate = {
            Triple(coordinate(70.0), edgeDouble(100.0, 1_000_000.0), edgeFloat(0f, 360f))
        }) { (start, distance, bearing) ->
            val end = start.plus(distance, Bearing.from(bearing))
            val measured = start.distanceTo(end, false)
            val direction = start.bearingTo(end, false).value
            abs(measured - distance) <= 1 + distance * 1e-6 && abs((direction - bearing).IEEErem(360f)) < 0.05f
        }
    }

    @Test
    fun antipodesAreHalfwayAroundTheSphere() {
        val halfway = Coordinate(0.0, 0.0).distanceTo(Coordinate(0.0, 180.0), false)
        verifyForAll(-90..90, -180..0) { latitude, longitude ->
            val start = Coordinate(latitude.toDouble(), longitude.toDouble())
            val antipode = Coordinate(-latitude.toDouble(), longitude + 180.0)
            abs(start.distanceTo(antipode, false) - halfway) < 10
        }
    }

    @Test
    fun ellipsoidAndSphereDistancesAgree() {
        checkProperty(1000, seed = 1, generate = { coordinate() to coordinate() }) { (a, b) ->
            val vincenty = a.distanceTo(b)
            val sphere = a.distanceTo(b, false)
            // The sphere is within 0.6% of the ellipsoid
            abs(vincenty - sphere) <= 1 + sphere * 0.006f && abs(vincenty - b.distanceTo(a)) <= 1 + sphere * 1e-6f &&
                a.distanceTo(a) == 0f
        }
    }
}

package com.kylecorry.sol.science.geology

import com.kylecorry.lynx.anyBoolean
import com.kylecorry.lynx.anyDouble
import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyList
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyPair
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.assume
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.tests.anyCoordinate
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import org.junit.jupiter.api.Test

/**
 * Latitude and longitude boxes, which may cross the antimeridian.
 * Generated: boxes around random points, boxes of any width, and geofences from 1 m to 10,000 km.
 */
class CoordinateBoundsPropertyTest {

    // Clusters points around a random meridian so that the antimeridian is often crossed
    private fun anyPoints() = anyValue {
        val middle = anyDouble(-180.0, 180.0).value
        val spread = anyOf(30.0, 180.0).value
        val point = anyValue {
            Coordinate(anyDouble(-90.0, 90.0).value, middle + anyDouble(-spread, spread).value)
        }
        anyList(point, 1..7).value
    }

    // Edges on multiples of 10 degrees, so that boxes often share edges, and may be wider than half the world
    private fun anyBox() = anyValue {
        val south = anyInt(-9, 8).value
        val north = anyInt(south + 1, 9).value
        val longitude = anyInt(-18, 18)
        CoordinateBounds(north * 10.0, longitude.value * 10.0, south * 10.0, longitude.value * 10.0)
    }

    // Locations every 5 degrees, which includes every box edge and the space between edges
    private fun locationsIn(bounds: CoordinateBounds): List<Coordinate> {
        return (-90..90 step 5).flatMap { latitude ->
            (-180..180 step 5).map { Coordinate(latitude.toDouble(), it.toDouble()) }
        }.filter { bounds.contains(it) }
    }

    private data class Fence(val geofence: Geofence, val location: Coordinate)

    // A geofence and a location inside it, usually close to its edge
    private fun anyFence() = anyValue {
        val center = anyCoordinate().value
        val radius = anyOf(1.0, 1_000.0, 100_000.0, 2_000_000.0, 10_000_000.0).value
        val distance = radius * if (anyBoolean().value) 0.999 else anyDouble(0.0, 0.999).value
        val location = center.plus(distance, Bearing.from(anyFloat(0f, 360f).value))
        Fence(Geofence(center, Distance.meters(radius.toFloat())), location)
    }

    @Test
    fun `bounds contain the points they were made from`() {
        checkThat(anyPoints()).satisfies { points ->
            val bounds = CoordinateBounds.from(points)
            points.all { bounds.contains(it) }
        }
    }

    @Test
    fun `bounds contain their center`() {
        checkThat(anyPoints()).satisfies { points ->
            val bounds = CoordinateBounds.from(points)
            bounds.contains(bounds.center)
        }
    }

    @Test
    fun `grown bounds still contain the points`() {
        checkThat(anyPair(anyPoints(), anyFloat(0f, 2f))).satisfies { points, percent ->
            val grown = CoordinateBounds.from(points).grow(percent)
            points.all { grown.contains(it) }
        }
    }

    @Test
    fun `bounds intersection is symmetric`() {
        checkThat(anyPair(anyBox(), anyBox())).satisfies { a, b ->
            a.intersects(b) == b.intersects(a)
        }
    }

    @Test
    fun `bounds that share a location intersect`() {
        checkThat(anyPair(anyBox(), anyBox())).satisfies { a, b ->
            assume(locationsIn(a).any { b.contains(it) })
            a.intersects(b)
        }
    }

    @Test
    fun `bounds contain other bounds exactly when they contain all of their locations`() {
        checkThat(anyPair(anyBox(), anyBox())).satisfies { a, b ->
            a.contains(b) == locationsIn(b).all { a.contains(it) }
        }
    }

    @Test
    fun `the bounds of a geofence contain every location inside it`() {
        checkThat(anyFence()).satisfies { (geofence, location) ->
            assume(geofence.contains(location))
            CoordinateBounds.from(geofence).contains(location)
        }
    }
}

package com.kylecorry.sol.science.geology

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeDouble
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.lynx.edgeInt
import com.kylecorry.sol.tests.coordinate
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * Latitude and longitude boxes, which may cross the antimeridian.
 * Generated: boxes around random points, boxes of any width, and geofences from 1 m to 10,000 km.
 */
class CoordinateBoundsPropertyTest {

    // Clusters points around a random meridian so that the antimeridian is often crossed
    private fun Random.points(): List<Coordinate> {
        val middle = edgeDouble(-180.0, 180.0)
        val spread = if (nextBoolean()) 30.0 else 180.0
        return List(edgeInt(1..7)) {
            Coordinate(edgeDouble(-90.0, 90.0), middle + edgeDouble(-spread, spread))
        }
    }

    // Edges on multiples of 10 degrees, so that boxes often share edges, and may be wider than half the world
    private fun Random.box(): CoordinateBounds {
        val south = edgeInt(-9..8)
        val north = edgeInt(south + 1..9)
        return CoordinateBounds(north * 10.0, edgeInt(-18..18) * 10.0, south * 10.0, edgeInt(-18..18) * 10.0)
    }

    // Locations every 5 degrees, which includes every box edge and the space between edges
    private fun locationsIn(bounds: CoordinateBounds): List<Coordinate> {
        return (-90..90 step 5).flatMap { latitude ->
            (-180..180 step 5).map { Coordinate(latitude.toDouble(), it.toDouble()) }
        }.filter { bounds.contains(it) }
    }

    private data class Fence(val geofence: Geofence, val location: Coordinate)

    // A geofence and a location inside it, usually close to its edge
    private fun Random.fence(): Fence {
        val center = coordinate()
        val radius = listOf(1.0, 1_000.0, 100_000.0, 2_000_000.0, 10_000_000.0).random(this)
        val distance = radius * if (nextBoolean()) 0.999 else edgeDouble(0.0, 0.999)
        val location = center.plus(distance, Bearing.from(edgeFloat(0f, 360f)))
        return Fence(Geofence(center, Distance.meters(radius.toFloat())), location)
    }

    @Test
    fun `bounds contain the points they were made from`() {
        checkProperty(300, generate = { points() }) { points ->
            val bounds = CoordinateBounds.from(points)
            points.all { bounds.contains(it) }
        }
    }

    @Test
    fun `bounds contain their center`() {
        checkProperty(300, generate = { points() }) { points ->
            val bounds = CoordinateBounds.from(points)
            bounds.contains(bounds.center)
        }
    }

    @Test
    fun `grown bounds still contain the points`() {
        checkProperty(300, generate = { points() to edgeFloat(0f, 2f) }) { (points, percent) ->
            val grown = CoordinateBounds.from(points).grow(percent)
            points.all { grown.contains(it) }
        }
    }

    @Test
    fun `bounds intersection is symmetric`() {
        checkProperty(300, generate = { box() to box() }) { (a, b) ->
            a.intersects(b) == b.intersects(a)
        }
    }

    @Test
    fun `bounds that share a location intersect`() {
        checkProperty(300, generate = { box() to box() }) { (a, b) ->
            locationsIn(a).none { b.contains(it) } || a.intersects(b)
        }
    }

    @Test
    fun `bounds contain other bounds exactly when they contain all of their locations`() {
        checkProperty(1000, generate = { box() to box() }) { (a, b) ->
            a.contains(b) == locationsIn(b).all { a.contains(it) }
        }
    }

    @Test
    fun `the bounds of a geofence contain every location inside it`() {
        checkProperty(2000, generate = { fence() }) { (geofence, location) ->
            !geofence.contains(location) || CoordinateBounds.from(geofence).contains(location)
        }
    }
}

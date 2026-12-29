package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.verifyForAll
import com.kylecorry.sol.science.geography.formatting.MGRSCoordinateFormat
import com.kylecorry.sol.science.geography.formatting.USNGCoordinateFormat
import com.kylecorry.sol.science.geography.formatting.UTMCoordinateFormat
import com.kylecorry.sol.science.geology.CoordinateBounds
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.math.cos
import kotlin.random.Random

class GeographyPropertyTest {

    // Favors the poles, antimeridian, equator and whole degrees, where rounding and wrapping go wrong
    private fun Random.degrees(limit: Int): Double {
        return when (nextInt(5)) {
            0 -> limit.toDouble() * nextInt(-1, 2)
            1 -> nextInt(-limit, limit + 1).toDouble()
            2 -> (nextInt(-limit, limit) + 0.9999999).coerceIn(-limit.toDouble(), limit.toDouble())
            else -> nextDouble(-limit.toDouble(), limit.toDouble())
        }
    }

    private fun Random.coordinate(maxLatitude: Int = 90) = Coordinate(degrees(maxLatitude), degrees(180))

    private fun isNear(a: Coordinate, b: Coordinate?, degrees: Double): Boolean {
        return b != null && abs(a.latitude - b.latitude) <= degrees &&
            abs((a.longitude - b.longitude).IEEErem(360.0)) * cos(Math.toRadians(a.latitude)) <= degrees
    }

    // Clusters points around a random meridian so that the antimeridian is often crossed
    private fun Random.points(): List<Coordinate> {
        val middle = degrees(180)
        val spread = if (nextBoolean()) 30.0 else 180.0
        return List(nextInt(1, 8)) {
            Coordinate(degrees(90), middle + nextDouble(-spread, spread))
        }
    }

    @Test
    fun grownBoundsStillContainThePoints() {
        checkProperty(3000, seed = 1, generate = { points() to nextDouble(0.0, 2.0).toFloat() }) { (points, percent) ->
            val grown = CoordinateBounds.from(points).grow(percent)
            points.all { grown.contains(it) }
        }
    }

    @Test
    fun gridFormatsCanBeParsed() {
        // Each grid rounds to the nearest meter
        val formats = listOf(UTMCoordinateFormat(), MGRSCoordinateFormat(), USNGCoordinateFormat())
        checkProperty(3000, seed = 1, generate = { coordinate() }) { location ->
            formats.all { format ->
                isNear(location, format.parse(format.toString(location)), 5e-5)
            }
        }
    }

    @Test
    fun gridFormatsCanBeParsedOnGridEdges() {
        val format = MGRSCoordinateFormat()
        // Just below the equator, and the eastern edge of zone 31V
        val edges = listOf(-180, -158, -3, 0, 45, 179).flatMap { lon ->
            listOf(-1e-7, -4e-6).map { Coordinate(it, lon.toDouble()) }
        } + listOf(56, 60, 63).flatMap { lat ->
            listOf(-1e-7, -4e-6).map { Coordinate(lat.toDouble(), 3 + it) }
        }
        verifyForAll(edges) { location ->
            isNear(location, format.parse(format.toString(location)), 5e-5)
        }
    }
}

package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkProperty
import com.kylecorry.sol.science.geology.CoordinateBounds
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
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
}

package com.kylecorry.sol.math

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeDouble
import com.kylecorry.sol.math.arithmetic.Arithmetic
import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.random.Random

class AnglePropertyTest {

    // Mixes exact multiples of 90 (the wrapping boundaries) with arbitrary angles
    private fun Random.angle(): Double {
        return if (nextBoolean()) nextInt(-20, 20) * 90.0 else edgeDouble(-2000.0, 2000.0)
    }

    private fun isSameAngle(a: Double, b: Double, tolerance: Double): Boolean {
        return abs((a - b).IEEErem(360.0)) <= tolerance
    }

    @Test
    fun normalizedAnglesAreEquivalentAndInRange() {
        checkProperty(200, seed = 1, generate = { angle() }) { angle ->
            val normalized = Trigonometry.normalizeAngle(angle)
            val bearing = Bearing.from(angle.toFloat()).value
            normalized >= 0 && normalized < 360 && isSameAngle(angle, normalized, 1e-8) &&
                bearing >= 0 && bearing < 360 && isSameAngle(angle.toFloat().toDouble(), bearing.toDouble(), 1e-3)
        }
    }

    @Test
    fun wrappedValuesAreInRange() {
        checkProperty(200, seed = 1, generate = { angle() }) { angle ->
            val wrapped = Arithmetic.wrap(angle, -180.0, 180.0)
            val longitude = Coordinate(0.0, angle).longitude
            wrapped in -180.0..180.0 && isSameAngle(angle, wrapped, 1e-8) &&
                longitude in -180.0..180.0 && isSameAngle(angle, longitude, 1e-6)
        }
    }

    @Test
    fun deltaAngleIsTheShortestTurn() {
        checkProperty(200, seed = 1, generate = { angle() to angle() }) { (from, to) ->
            val delta = Trigonometry.deltaAngle(from, to)
            abs(delta) <= 180 + 1e-8 && isSameAngle(from + delta, to, 1e-8)
        }
    }
}

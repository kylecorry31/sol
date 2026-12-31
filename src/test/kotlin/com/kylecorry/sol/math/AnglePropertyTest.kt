package com.kylecorry.sol.math

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseDouble
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.math.arithmetic.Arithmetic
import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.random.Random

/**
 * Keeping angles within a range.
 * Generated: angles up to 2000 degrees, half of them exact multiples of 90, which are where wrapping happens.
 */
class AnglePropertyTest {

    private fun Random.angle(): Double {
        return if (nextBoolean()) nextInt(-20, 20) * 90.0 else edgeCaseDouble(-2000.0, 2000.0)
    }

    private fun isSameAngle(a: Double, b: Double, tolerance: Double): Boolean {
        return abs((a - b).IEEErem(360.0)) <= tolerance
    }

    @Test
    fun `a normalized angle is the same angle from 0 to 360`() {
        checkThat(everySample(200) { angle() }).satisfies { angle ->
            val normalized = Trigonometry.normalizeAngle(angle)
            normalized >= 0 && normalized < 360 && isSameAngle(angle, normalized, 1e-8)
        }
    }

    // Bearings are floats, so the angle is compared after converting to a float
    @Test
    fun `a bearing is the same angle from 0 to 360`() {
        checkThat(everySample(200) { angle() }).satisfies { angle ->
            val bearing = Bearing.from(angle.toFloat()).value
            bearing >= 0 && bearing < 360 && isSameAngle(angle.toFloat().toDouble(), bearing.toDouble(), 1e-3)
        }
    }

    @Test
    fun `a wrapped angle is the same angle within the range`() {
        checkThat(everySample(200) { angle() }).satisfies { angle ->
            val wrapped = Arithmetic.wrap(angle, -180.0, 180.0)
            wrapped in -180.0..180.0 && isSameAngle(angle, wrapped, 1e-8)
        }
    }

    // Coordinates are only precise to 7 decimal places
    @Test
    fun `a longitude is the same angle from -180 to 180`() {
        checkThat(everySample(200) { angle() }).satisfies { angle ->
            val longitude = Coordinate(0.0, angle).longitude
            longitude in -180.0..180.0 && isSameAngle(angle, longitude, 1e-6)
        }
    }

    @Test
    fun `the delta angle is the shortest turn from one angle to the other`() {
        checkThat(everySample(200) { angle() to angle() }).satisfies { (from, to) ->
            val delta = Trigonometry.deltaAngle(from, to)
            abs(delta) <= 180 + 1e-8 && isSameAngle(from + delta, to, 1e-8)
        }
    }
}

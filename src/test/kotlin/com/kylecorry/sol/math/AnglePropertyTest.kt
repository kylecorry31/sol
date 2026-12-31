package com.kylecorry.sol.math

import com.kylecorry.lynx.anyBoolean
import com.kylecorry.lynx.anyDouble
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyPair
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.math.arithmetic.Arithmetic
import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.IEEErem
import kotlin.math.abs

/**
 * Keeping angles within a range.
 * Generated: angles up to 2000 degrees, half of them exact multiples of 90, which are where wrapping happens.
 */
class AnglePropertyTest {

    private fun anyAngle() = anyValue {
        if (anyBoolean().value) anyInt(-20, 19).value * 90.0 else anyDouble(-2000.0, 2000.0).value
    }

    private fun isSameAngle(a: Double, b: Double, tolerance: Double): Boolean {
        return abs((a - b).IEEErem(360.0)) <= tolerance
    }

    @Test
    fun `a normalized angle is the same angle from 0 to 360`() {
        checkThat(anyAngle()).satisfies { angle ->
            val normalized = Trigonometry.normalizeAngle(angle)
            normalized >= 0 && normalized < 360 && isSameAngle(angle, normalized, 1e-8)
        }
    }

    // Bearings are floats, so the angle is compared after converting to a float
    @Test
    fun `a bearing is the same angle from 0 to 360`() {
        checkThat(anyAngle()).satisfies { angle ->
            val bearing = Bearing.from(angle.toFloat()).value
            bearing >= 0 && bearing < 360 && isSameAngle(angle.toFloat().toDouble(), bearing.toDouble(), 1e-3)
        }
    }

    @Test
    fun `a wrapped angle is the same angle within the range`() {
        checkThat(anyAngle()).satisfies { angle ->
            val wrapped = Arithmetic.wrap(angle, -180.0, 180.0)
            wrapped in -180.0..180.0 && isSameAngle(angle, wrapped, 1e-8)
        }
    }

    // Coordinates are only precise to 7 decimal places
    @Test
    fun `a longitude is the same angle from -180 to 180`() {
        checkThat(anyAngle()).satisfies { angle ->
            val longitude = Coordinate(0.0, angle).longitude
            longitude in -180.0..180.0 && isSameAngle(angle, longitude, 1e-6)
        }
    }

    @Test
    fun `the delta angle is the shortest turn from one angle to the other`() {
        checkThat(anyPair(anyAngle(), anyAngle())).satisfies { from, to ->
            val delta = Trigonometry.deltaAngle(from, to)
            abs(delta) <= 180 + 1e-8 && isSameAngle(from + delta, to, 1e-8)
        }
    }
}

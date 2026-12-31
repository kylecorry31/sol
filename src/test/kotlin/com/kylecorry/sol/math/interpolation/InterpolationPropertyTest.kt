package com.kylecorry.sol.math.interpolation

import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyPair
import com.kylecorry.lynx.anySet
import com.kylecorry.lynx.anyTriple
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * Interpolating between points, and finding multiples within a range.
 * Generated: up to 6 points with distinct whole x values, and ranges in hundredths and whole numbers.
 */
class InterpolationPropertyTest {

    // Distinct x values, in any order
    private fun anyPoints(minimum: Int) = anyValue {
        val xs = anySet(anyInt(-10, 10), minimum..6).value
        xs.map { Vector2(it.toFloat(), anyFloat(-10f, 10f).value) }
    }

    // The slope and intercept
    private fun anyWholeLine() = anyPair(anyInt(-3, 3), anyInt(-3, 3))

    private data class Multiples(val start: Int, val end: Int, val multiple: Int)

    private fun anyMultiples() = anyValue {
        val bound = anyInt(-200, 200)
        Multiples(bound.value, bound.value, anyOf(1, 2, 5, 25).value)
    }

    // Newton interpolation is unstable with many points, so it is only checked with up to 4
    @Test
    fun `interpolators pass through their points`() {
        checkThat(anyPair(anyPoints(2), anyInt(1, 3))).satisfies { points, order ->
            val interpolators = listOfNotNull(
                LinearInterpolator(points),
                LocalNewtonInterpolator(points, order.coerceAtMost(points.size - 1)),
                NewtonInterpolator(points.sortedBy { it.x }).takeIf { points.size <= 4 }
            )
            interpolators.all { interpolator ->
                points.all { abs(interpolator.interpolate(it.x) - it.y) < 0.05f }
            }
        }
    }

    @Test
    fun `interpolators reproduce a line`() {
        checkThat(anyTriple(anyPoints(3), anyWholeLine(), anyFloat(-15f, 15f))).satisfies { points, line, x ->
            val onLine = points.map { Vector2(it.x, line.first * it.x + line.second) }.sortedBy { it.x }
            val expected = line.first * x + line.second
            listOf(LinearInterpolator(onLine), LocalNewtonInterpolator(onLine, 2))
                .all { abs(it.interpolate(x) - expected) < 0.05f }
        }
    }

    // The same range is checked as whole numbers, and as hundredths, which aren't exact in binary
    @Test
    fun `every multiple in the range is returned`() {
        checkThat(anyMultiples()).satisfies { (start, end, multiple) ->
            val expected = (start..end).filter { it % multiple == 0 }
            val doubles = Interpolation.getMultiplesBetween(start / 100.0, end / 100.0, multiple / 100.0)
            val floats = Interpolation.getMultiplesBetween(start / 100f, end / 100f, multiple / 100f)
            val integers = Interpolation.getMultiplesBetween(start.toFloat(), end.toFloat(), multiple.toFloat())
            integers.map { it.toInt() } == expected && doubles.size == expected.size &&
                doubles.indices.all { abs(doubles[it] - expected[it] / 100.0) < 1e-9 } &&
                floats.size == expected.size && floats.indices.all { abs(floats[it] - expected[it] / 100f) < 1e-3f }
        }
    }
}

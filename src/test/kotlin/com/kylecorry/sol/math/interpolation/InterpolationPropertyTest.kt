package com.kylecorry.sol.math.interpolation

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.lynx.edgeInt
import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

class InterpolationPropertyTest {

    // Distinct x values, in any order
    private fun Random.points(minimum: Int): List<Vector2> {
        val xs = (-10..10).shuffled(this).take(nextInt(minimum, 7))
        return xs.map { Vector2(it.toFloat(), edgeFloat(-10f, 10f)) }
    }

    @Test
    fun interpolatorsPassThroughTheirPoints() {
        checkProperty(300, seed = 1, generate = { points(2) to nextInt(1, 4) }) { (points, order) ->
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
    fun interpolatorsReproduceALine() {
        checkProperty(300, seed = 1, generate = {
            Triple(points(3), nextInt(-3, 4) to nextInt(-3, 4), edgeFloat(-15f, 15f))
        }) { (points, line, x) ->
            val onLine = points.map { Vector2(it.x, line.first * it.x + line.second) }.sortedBy { it.x }
            val expected = line.first * x + line.second
            listOf(LinearInterpolator(onLine), LocalNewtonInterpolator(onLine, 2))
                .all { abs(it.interpolate(x) - expected) < 0.05f }
        }
    }

    @Test
    fun multiplesAreEveryMultipleInTheRange() {
        checkProperty(300, seed = 1, generate = {
            val multiple = listOf(1, 2, 5, 25).random(this)
            Triple(edgeInt(-200..200), edgeInt(-200..200), multiple)
        }) { (start, end, multiple) ->
            val expected = (start..end).filter { it % multiple == 0 }
            // Hundredths aren't exact in binary
            val doubles = Interpolation.getMultiplesBetween(start / 100.0, end / 100.0, multiple / 100.0)
            val floats = Interpolation.getMultiplesBetween(start / 100f, end / 100f, multiple / 100f)
            val integers = Interpolation.getMultiplesBetween(start.toFloat(), end.toFloat(), multiple.toFloat())
            integers.map { it.toInt() } == expected && doubles.size == expected.size &&
                doubles.indices.all { abs(doubles[it] - expected[it] / 100.0) < 1e-9 } &&
                floats.size == expected.size && floats.indices.all { abs(floats[it] - expected[it] / 100f) < 1e-3f }
        }
    }
}

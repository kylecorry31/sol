package com.kylecorry.sol.math.filters

import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyList
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.assume
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * LOESS smoothing.
 * Generated: 3 to 30 unevenly spaced points on a line, in any order, with a span of 30% to 100% of the points.
 */
class LoessFilterPropertyTest {

    private data class Line(val xs: List<Float>, val slope: Int, val intercept: Int, val span: Float) {
        val points get() = xs.map { Vector2(it, slope * it + intercept) }
    }

    // Distinct whole x values, so that gaps between neighbors range from 1 to the width
    private fun anyStraightLine(width: Int) = anyValue {
        val xs = anyList(anyInt(0, width), 3..30).value.distinct().map { it.toFloat() }
        Line(xs, anyInt(-5, 5).value, anyInt(-100, 100).value, anyOf(0.3f, 0.5f, 0.6f, 1f).value)
    }

    // Allows for rounding in proportion to the size of the values, which reach about 5,000
    private fun matches(actual: List<Float>, expected: List<Vector2>): Boolean {
        return actual.indices.all { abs(actual[it] - expected[it].y) < 0.1f }
    }

    private fun smooth2D(line: Line, robustnessIterations: Int): List<Float> {
        return LoessFilter2D(line.span, robustnessIterations).filter(line.points).map { it.y }
    }

    // Neighbors which are very close together compared to the span are deliberately averaged instead of fitting a
    // slope, which can leave the line. Those lines are not checked.
    @Test
    fun `robustness iterations do not move points which are already on a line`() {
        checkThat(anyStraightLine(1000)).satisfies { line ->
            assume(matches(smooth2D(line, 0), line.points))
            matches(smooth2D(line, 2), line.points)
        }
    }

    @Test
    fun `smoothing points on a line leaves them on the line`() {
        checkThat(anyStraightLine(1000)).satisfies { line ->
            val smoothed = LoessFilter(line.span).filter(line.xs.map { listOf(it) }, line.points.map { it.y })
            matches(smoothed, line.points)
        }
    }
}

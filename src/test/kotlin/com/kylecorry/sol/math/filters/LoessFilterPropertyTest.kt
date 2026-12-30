package com.kylecorry.sol.math.filters

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeInt
import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * LOESS smoothing.
 * Generated: 3 to 30 unevenly spaced points on a line, in any order, with a span of 30% to 100% of the points.
 */
class LoessFilterPropertyTest {

    private data class Line(val xs: List<Float>, val slope: Int, val intercept: Int, val span: Float) {
        val points get() = xs.map { Vector2(it, slope * it + intercept) }
    }

    // Distinct whole x values, so that gaps between neighbors range from 1 to the width
    private fun Random.line(width: Int): Line {
        val xs = List(edgeInt(3..30)) { edgeInt(0..width).toFloat() }.distinct()
        return Line(xs, edgeInt(-5..5), edgeInt(-100..100), listOf(0.3f, 0.5f, 0.6f, 1f).random(this))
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
        checkProperty(3000, generate = { line(1000) }) { line ->
            !matches(smooth2D(line, 0), line.points) || matches(smooth2D(line, 2), line.points)
        }
    }

    @Test
    fun `smoothing points on a line leaves them on the line`() {
        checkProperty(1000, generate = { line(1000) }) { line ->
            val smoothed = LoessFilter(line.span).filter(line.xs.map { listOf(it) }, line.points.map { it.y })
            matches(smoothed, line.points)
        }
    }
}

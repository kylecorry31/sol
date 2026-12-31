package com.kylecorry.sol.math.filters

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.geometry.Geometry
import org.junit.jupiter.api.Test
import kotlin.random.Random

/** Simplifies generated paths on a small integer grid so ties and repeated points occur often. */
internal class RDPFilterPropertyTest {

    /** At least two points so every result has a segment. */
    private fun Random.path() = List(nextInt(2, 100)) {
        Vector2(nextInt(-8, 9).toFloat(), nextInt(-8, 9).toFloat())
    }

    @Test
    fun `retained indices run from the first point to the last in strictly increasing order`() {
        checkThat(everySample { path() to nextFloat() * 10 }).satisfies { (points, tolerance) ->
            val kept = RDPFilter.filterIndices(points, tolerance)
            kept.first() == 0 && kept.last() == points.lastIndex && kept.asList().zipWithNext().all { (a, b) -> a < b }
        }
    }

    @Test
    fun `each omitted point is within tolerance of the line through its retained neighbors`() {
        checkThat(everySample { path() to nextFloat() * 10 }).satisfies { (points, tolerance) ->
            val kept = RDPFilter.filterIndices(points, tolerance)
            kept.asList().zipWithNext().all { (a, b) ->
                (a + 1 until b).all { i ->
                    Geometry.pointLineDistance(points[i], points[a], points[b]) <= tolerance
                }
            }
        }
    }

    @Test
    fun `increasing tolerance never introduces a new vertex`() {
        checkThat(everySample { path() to nextFloat() * 5 }).satisfies { (points, tolerance) ->
            val detailed = RDPFilter.filterIndices(points, tolerance).toSet()
            RDPFilter.filterIndices(points, tolerance * 2).all { it in detailed }
        }
    }
}

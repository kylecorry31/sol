package com.kylecorry.sol.math.filters

import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyList
import com.kylecorry.lynx.anyPair
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.geometry.Geometry
import org.junit.jupiter.api.Test

/** Simplifies generated paths on a small integer grid so ties and repeated points occur often. */
internal class RDPFilterPropertyTest {

    /** At least two points so every result has a segment. */
    private fun anyPath() = anyList(anyValue {
        val coordinate = anyInt(-8, 8)
        Vector2(coordinate.value.toFloat(), coordinate.value.toFloat())
    }, 2..99)

    @Test
    fun `retained indices run from the first point to the last in strictly increasing order`() {
        checkThat(anyPair(anyPath(), anyFloat(0f, 10f))).satisfies { points, tolerance ->
            val kept = RDPFilter.filterIndices(points, tolerance)
            kept.first() == 0 && kept.last() == points.lastIndex && kept.asList().zipWithNext().all { (a, b) -> a < b }
        }
    }

    @Test
    fun `each omitted point is within tolerance of the line through its retained neighbors`() {
        checkThat(anyPair(anyPath(), anyFloat(0f, 10f))).satisfies { points, tolerance ->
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
        checkThat(anyPair(anyPath(), anyFloat(0f, 5f))).satisfies { points, tolerance ->
            val detailed = RDPFilter.filterIndices(points, tolerance).toSet()
            RDPFilter.filterIndices(points, tolerance * 2).all { it in detailed }
        }
    }
}

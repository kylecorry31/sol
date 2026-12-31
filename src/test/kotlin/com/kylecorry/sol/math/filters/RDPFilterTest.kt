package com.kylecorry.sol.math.filters

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.geometry.Geometry
import com.kylecorry.sol.math.geometry.Line
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class RDPFilterTest {

    @Test
    fun pointAtToleranceIsRemovedAndFirstTieWins() {
        val points = listOf(Vector2(0f, 0f), Vector2(1f, 1f), Vector2(2f, 1f), Vector2(3f, 0f))
        assertArrayEquals(intArrayOf(0, 3), RDPFilter.filterIndices(points, 1f))
        assertArrayEquals(intArrayOf(0, 1, 3), RDPFilter.filterIndices(points, 0.5f))
    }

    @Test
    fun longStraightPathKeepsOnlyEndpoints() {
        val points = List(100_000) { Vector2(it.toFloat(), 0f) }
        assertArrayEquals(intArrayOf(0, points.lastIndex), RDPFilter.filterIndices(points, 0f))
    }

    @Test
    fun closedPathKeepsTheFarthestPoint() {
        val origin = Vector2(0f, 0f)
        val points = listOf(origin, origin, Vector2(3f, 4f), origin)
        assertArrayEquals(intArrayOf(0, 2, 3), RDPFilter.filterIndices(points, 4f))
    }

    @Test
    fun filter() {

        val points = listOf(
            Vector2(0f, 0f),
            Vector2(1f, 1f),
            Vector2(2f, 2f),
            Vector2(3f, 1f),
            Vector2(4f, 1f)
        )

        val expected1 = listOf(
            Vector2(0f, 0f),
            Vector2(2f, 2f),
            Vector2(4f, 1f)
        )

        val expected2 = listOf(
            Vector2(0f, 0f),
            Vector2(2f, 2f),
            Vector2(3f, 1f),
            Vector2(4f, 1f)
        )

        val rdp1 =
            RDPFilter<Vector2>(0.5f) { point, start, end ->
                Geometry.pointLineDistance(
                    point,
                    Line(start, end)
                )
            }

        val rdp2 =
            RDPFilter<Vector2>(0.01f) { point, start, end ->
                Geometry.pointLineDistance(
                    point,
                    Line(start, end)
                )
            }

        val filtered1 = rdp1.filter(points)

        assertEquals(expected1, filtered1)

        val filtered2 = rdp2.filter(points)

        assertEquals(expected2, filtered2)

        assertEquals(emptyList<Vector2>(), rdp1.filter(emptyList()))
    }

    @Test
    fun rdpFilterKeepsSinglePoint() {
        val point = Vector2(1f, 1f)
        val filter = RDPFilter<Vector2>(0.1f) { _, _, _ -> 0f }

        assertEquals(listOf(point), filter.filter(listOf(point)))
    }
}

package com.kylecorry.sol.math.geometry

import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.assume
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * Measuring polygons and testing what they contain.
 * Generated: triangles with whole number corners, at scales from 1 to 1000 and up to 100,000 from the origin.
 */
class PolygonPropertyTest {

    private data class Triangle(val corners: List<Vector2>, val offset: Vector2) {
        val atOrigin get() = Polygon(corners)
        val moved get() = Polygon(corners.map { it + offset })
    }

    private fun anyCorners(scale: Int) = anyValue {
        val coordinate = anyInt(-10, 10)
        List(3) { Vector2((coordinate.value * scale).toFloat(), (coordinate.value * scale).toFloat()) }
    }

    // Triangles with no area have no meaningful centroid
    private fun anyTriangle() = anyValue {
        val corners = anyCorners(1).value
        assume(Polygon(corners).area() > 0)
        val offset = anyInt(-100_000, 100_000)
        Triangle(corners, Vector2(offset.value.toFloat(), offset.value.toFloat()))
    }

    // Even coordinates, so that the middle of each side is exact
    private fun anyEvenTriangle() = anyValue { Polygon(anyCorners(2 * anyOf(1, 10, 1000).value).value) }

    private fun isNear(a: Vector2, b: Vector2, tolerance: Float): Boolean {
        return abs(a.x - b.x) <= tolerance && abs(a.y - b.y) <= tolerance
    }

    // Floats 100,000 from the origin are only precise to about 0.01
    @Test
    fun `moving a polygon moves its centroid with it`() {
        checkThat(anyTriangle()).satisfies { triangle ->
            isNear(triangle.moved.centroid(), triangle.atOrigin.centroid() + triangle.offset, 0.02f)
        }
    }

    @Test
    fun `moving a polygon does not change its area`() {
        checkThat(anyTriangle()).satisfies { triangle ->
            triangle.moved.area() == triangle.atOrigin.area()
        }
    }

    @Test
    fun `a polygon contains the middle of each of its sides`() {
        checkThat(anyEvenTriangle()).satisfies { polygon ->
            polygon.edges.all {
                Geometry.contains(polygon, Vector2((it.start.x + it.end.x) / 2, (it.start.y + it.end.y) / 2))
            }
        }
    }
}

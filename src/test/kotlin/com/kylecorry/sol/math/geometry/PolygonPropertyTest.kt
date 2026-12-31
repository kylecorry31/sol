package com.kylecorry.sol.math.geometry

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseInt
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * Measuring polygons and testing what they contain.
 * Generated: triangles with whole number corners, at scales from 1 to 1000 and up to 100,000 from the origin.
 */
class PolygonPropertyTest {

    private data class Triangle(val corners: List<Vector2>, val offset: Vector2) {
        val atOrigin get() = Polygon(corners)
        val moved get() = Polygon(corners.map { it + offset })
    }

    private fun Random.corners(scale: Int): List<Vector2> {
        return List(3) { Vector2((edgeCaseInt(-10..10) * scale).toFloat(), (edgeCaseInt(-10..10) * scale).toFloat()) }
    }

    // Triangles with no area have no meaningful centroid
    private fun Random.triangle(): Triangle {
        val corners = generateSequence { corners(1) }.first { Polygon(it).area() > 0 }
        val offset = Vector2(edgeCaseInt(-100_000..100_000).toFloat(), edgeCaseInt(-100_000..100_000).toFloat())
        return Triangle(corners, offset)
    }

    // Even coordinates, so that the middle of each side is exact
    private fun Random.evenTriangle(): Polygon {
        return Polygon(corners(2 * listOf(1, 10, 1000).random(this)))
    }

    private fun isNear(a: Vector2, b: Vector2, tolerance: Float): Boolean {
        return abs(a.x - b.x) <= tolerance && abs(a.y - b.y) <= tolerance
    }

    // Floats 100,000 from the origin are only precise to about 0.01
    @Test
    fun `moving a polygon moves its centroid with it`() {
        checkThat(everySample(1000) { triangle() }).satisfies { triangle ->
            isNear(triangle.moved.centroid(), triangle.atOrigin.centroid() + triangle.offset, 0.02f)
        }
    }

    @Test
    fun `moving a polygon does not change its area`() {
        checkThat(everySample(1000) { triangle() }).satisfies { triangle ->
            triangle.moved.area() == triangle.atOrigin.area()
        }
    }

    @Test
    fun `a polygon contains the middle of each of its sides`() {
        checkThat(everySample(1000) { evenTriangle() }).satisfies { polygon ->
            polygon.edges.all {
                Geometry.contains(polygon, Vector2((it.start.x + it.end.x) / 2, (it.start.y + it.end.y) / 2))
            }
        }
    }
}

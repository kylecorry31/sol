package com.kylecorry.sol.math.geometry

import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyPair
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.assume
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.sign

/**
 * Where line segments cross each other, circles, and rectangles.
 * Generated: shapes with small whole number coordinates.
 */
class IntersectionPropertyTest {

    // Small integers produce shared endpoints, parallel, vertical, horizontal and zero length lines
    private fun anyPoint() = anyValue {
        val coordinate = anyInt(-5, 5)
        Vector2(coordinate.value.toFloat(), coordinate.value.toFloat())
    }

    private fun anyLine() = anyValue { Line(anyPoint().value, anyPoint().value) }

    private fun side(a: Vector2, b: Vector2, p: Vector2) = sign((b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x))

    private fun distanceToSegment(point: Vector2, line: Line): Float {
        val direction = line.end - line.start
        val lengthSquared = direction.squaredMagnitude()
        if (lengthSquared == 0f) return point.distanceTo(line.start)
        val offset = point - line.start
        val t = ((offset.x * direction.x + offset.y * direction.y) / lengthSquared).coerceIn(0f, 1f)
        return point.distanceTo(Vector2(line.start.x + t * direction.x, line.start.y + t * direction.y))
    }

    // The segments cross when the ends of each are on opposite sides of the other. Parallel lines never cross.
    private fun crosses(a: Line, b: Line): Boolean {
        val d = a.end - a.start
        val e = b.end - b.start
        val isParallel = d.x * e.y - d.y * e.x == 0f
        return !isParallel &&
            side(a.start, a.end, b.start) * side(a.start, a.end, b.end) <= 0 &&
            side(b.start, b.end, a.start) * side(b.start, b.end, a.end) <= 0
    }

    private fun anyCircle() = anyValue { Circle(anyPoint().value, anyInt(0, 5).value.toFloat()) }

    @Test
    fun `segments intersect exactly when they cross`() {
        checkThat(anyPair(anyLine(), anyLine())).satisfies { a, b ->
            (IntersectionMath.getIntersection(a, b) != null) == crosses(a, b)
        }
    }

    @Test
    fun `a segment intersection is on both segments`() {
        checkThat(anyPair(anyLine(), anyLine())).satisfies { a, b ->
            val result = IntersectionMath.getIntersection(a, b)
            assume(result != null)
            distanceToSegment(result!!, a) < 1e-3f && distanceToSegment(result, b) < 1e-3f
        }
    }

    @Test
    fun `segment intersection does not depend on the order of the segments`() {
        checkThat(anyPair(anyLine(), anyLine())).satisfies { a, b ->
            val result = IntersectionMath.getIntersection(a, b)
            val swapped = IntersectionMath.getIntersection(b, a)
            if (result == null || swapped == null) result == swapped else result.distanceTo(swapped) < 1e-3f
        }
    }

    @Test
    fun `a line with no length does not intersect a circle`() {
        checkThat(anyPair(anyPoint(), anyCircle())).satisfies { point, circle ->
            IntersectionMath.getIntersection(Line(point, point), circle) == null
        }
    }

    @Test
    fun `circle intersections are on the circle`() {
        checkThat(anyPair(anyLine(), anyCircle())).satisfies { line, circle ->
            val result = IntersectionMath.getIntersection(line, circle)
            val direction = (line.end - line.start).normalize()
            assume(result != null)
            listOf(result!!.start, result.end).all {
                val point = Vector2(line.start.x + direction.x * it, line.start.y + direction.y * it)
                abs(point.distanceTo(circle.center) - circle.radius) < 1e-2f
            }
        }
    }

    // A line whose ends are the same point is not checked, since it has no direction to measure from
    @Test
    fun `a line which misses a circle stays outside of it`() {
        checkThat(anyPair(anyLine(), anyCircle())).satisfies { line, circle ->
            val d = line.end - line.start
            val offset = circle.center - line.start
            assume(line.start != line.end && IntersectionMath.getIntersection(line, circle) == null)
            abs(d.x * offset.y - d.y * offset.x) / d.magnitude() > circle.radius - 1e-3f
        }
    }

    private fun anyRectangle() = anyValue {
        val corner = anyInt(-5, 3)
        val length = anyInt(1, 5)
        val left = corner.value
        val bottom = corner.value
        Rectangle(left.toFloat(), (bottom + length.value).toFloat(), (left + length.value).toFloat(), bottom.toFloat())
    }

    private fun sides(rectangle: Rectangle) = listOf(
        Line(rectangle.topLeft, rectangle.topRight),
        Line(rectangle.bottomLeft, rectangle.bottomRight),
        Line(rectangle.topLeft, rectangle.bottomLeft),
        Line(rectangle.topRight, rectangle.bottomRight)
    )

    @Test
    fun `rectangle intersections are on the segment and a side`() {
        checkThat(anyPair(anyLine(), anyRectangle())).satisfies { line, rectangle ->
            IntersectionMath.getIntersection(line.start, line.end, rectangle).all { point ->
                distanceToSegment(point, line) < 1e-3f && sides(rectangle).any { distanceToSegment(point, it) < 1e-3f }
            }
        }
    }

    @Test
    fun `every side a segment crosses has a rectangle intersection`() {
        checkThat(anyPair(anyLine(), anyRectangle())).satisfies { line, rectangle ->
            val result = IntersectionMath.getIntersection(line.start, line.end, rectangle)
            sides(rectangle).mapNotNull { IntersectionMath.getIntersection(line, it) }
                .all { crossing -> result.any { it.distanceTo(crossing) < 1e-3f } }
        }
    }
}

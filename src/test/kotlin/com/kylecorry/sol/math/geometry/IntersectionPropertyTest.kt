package com.kylecorry.sol.math.geometry

import com.kylecorry.lynx.checkProperty
import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

class IntersectionPropertyTest {

    // Small integers produce shared endpoints, parallel, vertical, horizontal and zero length lines
    private fun Random.point() = Vector2(nextInt(-5, 6).toFloat(), nextInt(-5, 6).toFloat())

    private fun Random.line() = Line(point(), point())

    private fun side(a: Vector2, b: Vector2, p: Vector2) = sign((b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x))

    private fun distanceToSegment(point: Vector2, line: Line): Float {
        val direction = line.end - line.start
        val lengthSquared = direction.squaredMagnitude()
        if (lengthSquared == 0f) return point.distanceTo(line.start)
        val offset = point - line.start
        val t = ((offset.x * direction.x + offset.y * direction.y) / lengthSquared).coerceIn(0f, 1f)
        return point.distanceTo(Vector2(line.start.x + t * direction.x, line.start.y + t * direction.y))
    }

    @Test
    fun segmentIntersectionsMatchTheOrientationTest() {
        checkProperty(20000, seed = 1, generate = { line() to line() }) { (a, b) ->
            val result = IntersectionMath.getIntersection(a, b)
            val swapped = IntersectionMath.getIntersection(b, a)
            val d = a.end - a.start
            val e = b.end - b.start
            val isParallel = d.x * e.y - d.y * e.x == 0f
            val crosses = !isParallel &&
                side(a.start, a.end, b.start) * side(a.start, a.end, b.end) <= 0 &&
                side(b.start, b.end, a.start) * side(b.start, b.end, a.end) <= 0
            (result != null) == crosses && (swapped != null) == crosses && (result == null || (
                distanceToSegment(result, a) < 1e-3f && distanceToSegment(result, b) < 1e-3f &&
                    result.distanceTo(checkNotNull(swapped)) < 1e-3f
                ))
        }
    }

    @Test
    fun circleIntersectionsAreOnTheCircle() {
        checkProperty(10000, seed = 1, generate = { line() to Circle(point(), nextInt(0, 6).toFloat()) }) { (line, circle) ->
            val result = IntersectionMath.getIntersection(line, circle)
            val direction = (line.end - line.start).normalize()
            if (line.start == line.end) {
                // There is no line through a single point
                result == null
            } else if (result == null) {
                val d = line.end - line.start
                val offset = circle.center - line.start
                abs(d.x * offset.y - d.y * offset.x) / d.magnitude() > circle.radius - 1e-3f
            } else {
                listOf(result.start, result.end).all {
                    val point = Vector2(line.start.x + direction.x * it, line.start.y + direction.y * it)
                    abs(point.distanceTo(circle.center) - circle.radius) < 1e-2f
                }
            }
        }
    }

    private fun Random.rectangle(): Rectangle {
        val left = nextInt(-5, 4)
        val bottom = nextInt(-5, 4)
        return Rectangle(left.toFloat(), (bottom + nextInt(1, 6)).toFloat(), (left + nextInt(1, 6)).toFloat(), bottom.toFloat())
    }

    private fun sides(rectangle: Rectangle) = listOf(
        Line(rectangle.topLeft, rectangle.topRight),
        Line(rectangle.bottomLeft, rectangle.bottomRight),
        Line(rectangle.topLeft, rectangle.bottomLeft),
        Line(rectangle.topRight, rectangle.bottomRight)
    )

    @Test
    fun segmentRectangleIntersectionsAreWhereTheSidesAreCrossed() {
        checkProperty(20000, seed = 1, generate = { line() to rectangle() }) { (line, rectangle) ->
            val result = IntersectionMath.getIntersection(line.start, line.end, rectangle)
            val crossings = sides(rectangle).mapNotNull { IntersectionMath.getIntersection(line, it) }
            result.all { point ->
                distanceToSegment(point, line) < 1e-3f && sides(rectangle).any { distanceToSegment(point, it) < 1e-3f }
            } && crossings.all { crossing -> result.any { it.distanceTo(crossing) < 1e-3f } }
        }
    }
}

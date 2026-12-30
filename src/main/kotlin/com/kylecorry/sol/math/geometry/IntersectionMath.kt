package com.kylecorry.sol.math.geometry

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.algebra.Algebra
import com.kylecorry.sol.math.algebra.LinearEquation
import com.kylecorry.sol.math.arithmetic.Arithmetic
import com.kylecorry.sol.math.arithmetic.Arithmetic.square
import kotlin.math.absoluteValue
import kotlin.math.sqrt

internal object IntersectionMath {

    private const val RELATIVE_TOLERANCE = 1e-6f

    /**
     * Get the intersection of the circle and the infinite line which passes through the line segment
     * @return the distances from the start of the line segment (negative is before the start)
     */
    fun getIntersection(line: Line, circle: Circle): Range<Float>? {
        val direction = (line.end - line.start).normalize()
        val toCenter = circle.center - line.start
        val distanceToClosest = toCenter.x * direction.x + toCenter.y * direction.y
        val distanceFromCenter = cross(direction, toCenter)
        val halfChordSquared = square(circle.radius) - square(distanceFromCenter)
        // There is no single line through one point
        if (line.start == line.end || halfChordSquared < 0) {
            return null
        }
        val halfChord = sqrt(halfChordSquared)
        return Range(distanceToClosest - halfChord, distanceToClosest + halfChord)
    }

    fun getIntersection(line1: Line, line2: Line): Vector2? {
        val p = line1.start
        val r = line1.end - line1.start
        val q = line2.start
        val s = line2.end - line2.start

        val denominator = cross(r, s)
        if (Arithmetic.isZero(denominator)) {
            return null
        }

        val qMinusP = q - p
        val t = cross(qMinusP, s) / denominator
        val u = cross(qMinusP, r) / denominator

        if (!isBetweenZeroAndOne(t) || !isBetweenZeroAndOne(u)) {
            return null
        }

        return Vector2(p.x + t * r.x, p.y + t * r.y)
    }

    fun getIntersection(line: Line, rectangle: Rectangle): List<Vector2> {
        if (isOutsideRectangle(line, rectangle)) {
            return emptyList()
        }

        if (line.isVertical) {
            return getVerticalIntersection(line, rectangle)
        }

        val equation = line.equation()
        val inverse = tryGetInverse(line, equation)
        val left = Vector2(rectangle.left, equation.evaluate(rectangle.left))
        val right = Vector2(rectangle.right, equation.evaluate(rectangle.right))
        val top = inverse?.let { Vector2(inverse.evaluate(rectangle.top), rectangle.top) }
        val bottom = inverse?.let { Vector2(inverse.evaluate(rectangle.bottom), rectangle.bottom) }

        val tolerance = getTolerance(rectangle)
        return listOfNotNull(
            left,
            right,
            top,
            bottom
        )
            .filter {
                it.x in rectangle.left - tolerance..rectangle.right + tolerance &&
                    it.y in rectangle.bottom - tolerance..rectangle.top + tolerance
            }
            .map {
                Vector2(
                    it.x.coerceIn(rectangle.left, rectangle.right),
                    it.y.coerceIn(rectangle.bottom, rectangle.top)
                )
            }
            // A corner is found by two sides, which may not round the same
            .fold(emptyList()) { points, point ->
                if (points.any { it.distanceTo(point) <= tolerance }) points else points + point
            }
    }

    fun getIntersection(a: Vector2, b: Vector2, rectangle: Rectangle): List<Vector2> {
        val line = Line(a, b)
        val intersection = getIntersection(line, rectangle)
        // Only include the intersection if it's on the line segment between A and B
        val minX = minOf(a.x, b.x)
        val maxX = maxOf(a.x, b.x)
        val minY = minOf(a.y, b.y)
        val maxY = maxOf(a.y, b.y)
        val tolerance = getTolerance(rectangle)
        return intersection.filter {
            it.x in minX - tolerance..maxX + tolerance && it.y in minY - tolerance..maxY + tolerance
        }
    }

    // How far a point may be from an edge and still be on it, to allow for float rounding
    private fun getTolerance(rectangle: Rectangle): Float {
        val largest = maxOf(
            rectangle.left.absoluteValue,
            rectangle.right.absoluteValue,
            rectangle.top.absoluteValue,
            rectangle.bottom.absoluteValue,
            1f
        )
        return largest * RELATIVE_TOLERANCE
    }

    private fun cross(a: Vector2, b: Vector2): Float {
        return a.x * b.y - a.y * b.x
    }

    private fun isOutsideRectangle(line: Line, rectangle: Rectangle): Boolean {
        val isLeftOfRectangle = line.start.x < rectangle.left && line.end.x < rectangle.left
        val isRightOfRectangle = line.start.x > rectangle.right && line.end.x > rectangle.right
        val isBelowRectangle = line.start.y < rectangle.bottom && line.end.y < rectangle.bottom
        val isAboveRectangle = line.start.y > rectangle.top && line.end.y > rectangle.top
        return listOf(
            isLeftOfRectangle,
            isRightOfRectangle,
            isBelowRectangle,
            isAboveRectangle
        ).any { it }
    }

    private fun getVerticalIntersection(line: Line, rectangle: Rectangle): List<Vector2> {
        val x = line.start.x
        if (x !in rectangle.left..rectangle.right) {
            return emptyList()
        }
        val top = Vector2(x, rectangle.top)
        val bottom = Vector2(x, rectangle.bottom)
        return listOf(top, bottom)
    }

    private fun tryGetInverse(line: Line, equation: LinearEquation): LinearEquation? {
        if (line.isHorizontal) {
            // Inverse is not defined for horizontal lines
            return null
        }
        return Algebra.inverse(equation)
    }

    private fun isBetweenZeroAndOne(value: Float, tolerance: Float = 0.00001f): Boolean {
        return value >= -tolerance && value <= 1f + tolerance || value.absoluteValue < tolerance
    }
}

package com.kylecorry.sol.math.geometry

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.Vector3
import org.junit.jupiter.api.Assertions.*

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

internal class GeometryTest {

    @Test
    fun containsCircle() {
        val circle1 = Circle(Vector2(0f, 0f), 1f)

        assertTrue(Geometry.contains(circle1, Vector2(0f, 0f)))
        assertTrue(Geometry.contains(circle1, Vector2(1f, 0f)))
        assertTrue(Geometry.contains(circle1, Vector2(0f, 1f)))
        assertTrue(Geometry.contains(circle1, Vector2(0.5f, 0.5f)))
    }

    @Test
    fun containsPolygonVector() {
        val pentagon = Polygon(
            listOf(
                Vector2(0f, 0f),
                Vector2(1f, 0f),
                Vector2(1.5f, 1f),
                Vector2(0.5f, 1.5f),
                Vector2(-0.5f, 1f)
            )
        )

        // Centered
        assertTrue(Geometry.contains(pentagon, Vector2(0.5f, 0.5f)))

        // Inside, towards top
        assertTrue(Geometry.contains(pentagon, Vector2(0.5f, 0.75f)))

        // On edge
        assertTrue(Geometry.contains(pentagon, Vector2(0.5f, 1f)))

        // On vertex
        assertTrue(Geometry.contains(pentagon, Vector2(0.5f, 1.5f)))

        // Outside
        assertFalse(Geometry.contains(pentagon, Vector2(0.5f, 1.6f)))
    }

    @Test
    fun getIntersectionLineCircle() {
        val line1 = Line(Vector2(0f, 0f), Vector2(3f, 0f))
        val line2 = Line(Vector2(-5f, -6f), Vector2(4f, 3f))
        val line3 = Line(Vector2(0.5f, 1f), Vector2(0.5f, -1f))
        val line4 = Line(Vector2(1f, 0f), Vector2(2f, 2f))
        val line5 = Line(Vector2(4f, 0f), Vector2(4f, 6f))

        val circle1 = Circle(Vector2(0f, 0f), 1f)
        val circle2 = Circle(Vector2(4f, 3f), 2f)

        val intersection1 = Geometry.getIntersection(line1, circle1)
        val intersection2 = Geometry.getIntersection(line2, circle1)
        val intersection3 = Geometry.getIntersection(line2, circle2)
        val intersection4 = Geometry.getIntersection(line1, circle2)
        val intersection5 = Geometry.getIntersection(line3, circle1)
        val intersection6 = Geometry.getIntersection(line4, circle1)
        val intersection7 = Geometry.getIntersection(line5, circle2)

        assertEquals(Line(Vector2(0f, 0f), Vector2(1f, 0f)), intersection1!!, 0.00001f)
        assertEquals(Line(Vector2(0f, -1f), Vector2(1f, 0f)), intersection2!!, 0.00001f)
        assertEquals(Line(Vector2(2.58579f, 1.58579f), Vector2(4f, 3f)), intersection3!!, 0.00001f)
        assertEquals(
            Line(Vector2(0.5f, 0.866025f), Vector2(0.5f, -0.866025f)),
            intersection5!!,
            0.00001f
        )
        assertEquals(Line(Vector2(1f, 0f), Vector2(1f, 0f)), intersection6!!, 0.00001f)
        assertEquals(Line(Vector2(4f, 5f), Vector2(4f, 1f)), intersection7!!, 0.00001f)
        assertNull(intersection4)
    }

    @ParameterizedTest
    @CsvSource(
        // Through the center
        "0, 0, 1000, 700, 500, 350, 100, 418.0768, 292.6538, 581.9232, 407.3462",
        "1000, 700, 0, 0, 500, 350, 100, 418.0768, 292.6538, 581.9232, 407.3462",
        // Off center
        "3000, 1200, 3300, 1500, 3100, 1350, 60, 3090.7217, 1290.7217, 3159.2783, 1359.2783",
        // Nearly vertical
        "500, 0, 500.1, 1000, 500, 500, 100, 500.04, 400, 500.06, 600",
        // Starts or ends in the circle
        "500, 350, 1000, 700, 500, 350, 100, 500, 350, 581.9232, 407.3462",
        "0, 0, 500, 350, 500, 350, 100, 418.0768, 292.6538, 500, 350",
        // Points at the circle but stops before it, or starts after it
        "0, 0, 400, 280, 500, 350, 100, , , , ",
        "600, 420, 1000, 700, 500, 350, 100, , , , ",
        "500, 0, 500, 390, 500, 500, 100, , , , ",
        // Passes beside the circle
        "0, 200, 1000, 900, 500, 350, 100, , , , ",
        // A point outside the circle
        "0, 0, 0, 0, 500, 350, 100, , , , ",
    )
    fun getIntersectionLineCircleAtLargeCoordinates(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        expectedX1: Float?,
        expectedY1: Float?,
        expectedX2: Float?,
        expectedY2: Float?
    ) {
        val line = Line(Vector2(x1, y1), Vector2(x2, y2))
        val circle = Circle(Vector2(cx, cy), radius)

        val actual = Geometry.getIntersection(line, circle)

        if (expectedX1 == null || expectedY1 == null || expectedX2 == null || expectedY2 == null) {
            assertNull(actual)
        } else {
            val expected = Line(Vector2(expectedX1, expectedY1), Vector2(expectedX2, expectedY2))
            assertEquals(expected, actual!!, 0.001f)
        }
        assertEquals(expectedX1 != null, Geometry.intersects(line, circle))
    }

    @Test
    fun getConnectedLinesHandlesClosedLoops() {
        val segments = listOf(
            Vector2(0f, 0f) to Vector2(1f, 0f),
            Vector2(1f, 0f) to Vector2(1f, 1f),
            Vector2(1f, 1f) to Vector2(0f, 1f),
            Vector2(0f, 1f) to Vector2(0f, 0f)
        )

        val lines = Geometry.getConnectedLines(segments)

        assertEquals(1, lines.size)
        assertEquals(5, lines.first().size)
        assertEquals(lines.first().first(), lines.first().last())
    }

    @ParameterizedTest
    @MethodSource("provideLineLineIntersections")
    fun getIntersectionLineLine(line1: Line, line2: Line, expected: Vector2?) {
        val actual = Geometry.getIntersection(line1, line2)

        if (expected == null) {
            assertNull(actual)
            assertFalse(Geometry.intersects(line1, line2))
        } else {
            assertEquals(expected, actual!!, 0.00001f)
            assertTrue(Geometry.intersects(line1, line2))
        }
    }

    @ParameterizedTest
    @CsvSource(
        "0, 0, 0, 0",
        "3, 1, 3, 1",
        // Before line
        "-1, -1, 0, 0",
        // After line
        "4, 2, 3, 1",
        // On line
        "1, 0.333333, 1, 0.333333",
        // Above line
        "1, 1, 1.2, 0.4",
        // Below line
        "1, -1, 0.6, 0.2"
    )
    fun snapToLine2DTo2D(x: Float, y: Float, expectedX: Float, expectedY: Float) {
        val x1 = 0f
        val y1 = 0f
        val x2 = 3f
        val y2 = 1f

        // Raw
        assertEquals(Vector2(expectedX, expectedY), Geometry.snapToLine(x, y, x1, y1, x2, y2), 0.00001f)

        // Objects
        assertEquals(
            Vector2(expectedX, expectedY),
            Geometry.snapToLine(Vector2(x, y), Line(Vector2(x1, y1), Vector2(x2, y2))),
            0.00001f
        )
    }

    @Test
    fun snapToLine2DTo2DZeroLengthLine() {
        assertEquals(Vector2(2f, 3f), Geometry.snapToLine(5f, -4f, 2f, 3f, 2f, 3f), 0.00001f)
    }

    @ParameterizedTest
    @CsvSource(
        "0, 0, 0, 0, 0",
        "3, 1, 3, 1, 2",
        // Before line
        "-1, -1, 0, 0, 0",
        // After line
        "4, 2, 3, 1, 2",
        // On line
        "1, 0.333333, 1, 0.333333, 0.666667",
        // Above line
        "1, 1, 1.2, 0.4, 0.8",
        // Below line
        "1, -1, 0.6, 0.2, 0.4"
    )
    fun snapToLine2DTo3D(x: Float, y: Float, expectedX: Float, expectedY: Float, expectedZ: Float) {
        val x1 = 0f
        val y1 = 0f
        val z1 = 0f
        val x2 = 3f
        val y2 = 1f
        val z2 = 2f

        // Raw
        assertEquals(
            Vector3(expectedX, expectedY, expectedZ),
            Geometry.snapToLine(Vector2(x, y), x1, y1, z1, x2, y2, z2),
            0.00001f
        )

        // Objects
        assertEquals(
            Vector3(expectedX, expectedY, expectedZ),
            Geometry.snapToLine(Vector2(x, y), x1, y1, z1, x2, y2, z2),
            0.00001f
        )
    }

    @ParameterizedTest
    @CsvSource(
        "0, 0, 0, 0, 0, 0",
        "3, 1, 3, 3, 1, 2",
        // Before line
        "-1, -1, -1, 0, 0, 0",
        // After line
        "4, 2, 3, 3, 1, 2",
        // On line
        "1, 0.333333, 0.666667, 1, 0.333333, 0.666667",
        // Above line
        "1, 1, 1, 1.2857, 0.4286, 0.8571",
        // Below line
        "1, -1, 0.8, 0.7714, 0.2571, 0.5143"
    )
    fun snapToLine3DTo3D(x: Float, y: Float, z: Float, expectedX: Float, expectedY: Float, expectedZ: Float) {
        val x1 = 0f
        val y1 = 0f
        val z1 = 0f
        val x2 = 3f
        val y2 = 1f
        val z2 = 2f

        // Raw
        assertEquals(
            Vector3(expectedX, expectedY, expectedZ),
            Geometry.snapToLine(Vector3(x, y, z), x1, y1, z1, x2, y2, z2),
            0.0001f
        )

        // Objects
        assertEquals(
            Vector3(expectedX, expectedY, expectedZ),
            Geometry.snapToLine(Vector3(x, y, z), x1, y1, z1, x2, y2, z2),
            0.0001f
        )
    }

    @Test
    fun snapToLine2DTo3DZeroLengthLine() {
        assertEquals(
            Vector3(2f, 3f, 4f),
            Geometry.snapToLine(5f, -4f, 2f, 3f, 4f, 2f, 3f, 4f),
            0.00001f
        )
    }

    @Test
    fun snapToLine3DTo3DZeroLengthLine() {
        assertEquals(
            Vector3(2f, 3f, 4f),
            Geometry.snapToLine(Vector3(5f, -4f, 1f), 2f, 3f, 4f, 2f, 3f, 4f),
            0.00001f
        )
    }

    @ParameterizedTest
    @CsvSource(
        "0, 1, 0, 0, 1, 0, 90",
        "-1, 0, 0, 0, 1, 0, 180",
        "1, 0, 0, 0, 0.5, 0.8660254, 60"
    )
    fun getInteriorAngle(
        previousX: Float,
        previousY: Float,
        currentX: Float,
        currentY: Float,
        nextX: Float,
        nextY: Float,
        expected: Float
    ) {
        assertEquals(
            expected,
            Geometry.getInteriorAngle(
                Vector2(previousX, previousY),
                Vector2(currentX, currentY),
                Vector2(nextX, nextY)
            ),
            0.0001f
        )
    }

    @Test
    fun getInteriorAngleReturnsZeroForDegenerateSegments() {
        assertEquals(
            0f,
            Geometry.getInteriorAngle(Vector2(0f, 0f), Vector2(0f, 0f), Vector2(1f, 0f)),
            0.0001f
        )
        assertEquals(
            0f,
            Geometry.getInteriorAngle(Vector2(1f, 0f), Vector2(0f, 0f), Vector2(0f, 0f)),
            0.0001f
        )
    }

    private fun assertEquals(expected: Line, actual: Line, delta: Float = 0f) {
        assertEquals(expected.start, actual.start, delta)
        assertEquals(expected.end, actual.end, delta)
    }

    private fun assertEquals(expected: Vector2, actual: Vector2, delta: Float = 0f) {
        assertEquals(expected.x, actual.x, delta)
        assertEquals(expected.y, actual.y, delta)
    }

    private fun assertEquals(expected: Vector3, actual: Vector3, delta: Float = 0f) {
        assertEquals(expected.x, actual.x, delta)
        assertEquals(expected.y, actual.y, delta)
        assertEquals(expected.z, actual.z, delta)
    }

    @ParameterizedTest
    @MethodSource("provideScaleToFit")
    fun scaleToFit(
        width: Float,
        height: Float,
        maxWidth: Float,
        maxHeight: Float,
        expected: Float
    ) {
        val actual = Geometry.scaleToFit(width, height, maxWidth, maxHeight)
        assertEquals(expected, actual, 0.00001f)
    }

    companion object {
        @JvmStatic
        fun provideLineLineIntersections(): Stream<Arguments> {
            return Stream.of(
                // Diagonal segments crossing at midpoint
                Arguments.of(
                    Line(Vector2(0f, 0f), Vector2(4f, 4f)),
                    Line(Vector2(0f, 4f), Vector2(4f, 0f)),
                    Vector2(2f, 2f)
                ),
                // Vertical segment crossing horizontal segment
                Arguments.of(
                    Line(Vector2(0f, 0f), Vector2(4f, 0f)),
                    Line(Vector2(2f, -2f), Vector2(2f, 2f)),
                    Vector2(2f, 0f)
                ),
                // Segments touching at a shared endpoint
                Arguments.of(
                    Line(Vector2(0f, 0f), Vector2(2f, 2f)),
                    Line(Vector2(2f, 2f), Vector2(4f, 0f)),
                    Vector2(2f, 2f)
                ),
                // Infinite lines cross, but the segments do not reach the crossing point
                Arguments.of(
                    Line(Vector2(0f, 0f), Vector2(1f, 1f)),
                    Line(Vector2(2f, 0f), Vector2(2f, 3f)),
                    null
                ),
                // Parallel horizontal segments with vertical separation
                Arguments.of(
                    Line(Vector2(0f, 0f), Vector2(4f, 0f)),
                    Line(Vector2(0f, 1f), Vector2(4f, 1f)),
                    null
                ),
                // Collinear horizontal segments with a gap between them
                Arguments.of(
                    Line(Vector2(0f, 0f), Vector2(1f, 0f)),
                    Line(Vector2(2f, 0f), Vector2(3f, 0f)),
                    null
                )
            )
        }

        @JvmStatic
        fun provideScaleToFit(): Stream<Arguments> {
            return Stream.of(
                // Square destination
                Arguments.of(2.0f, 2.0f, 2.0f, 2.0f, 1.0f),
                Arguments.of(1.0f, 1.0f, 2.0f, 2.0f, 2.0f),
                Arguments.of(4.0f, 4.0f, 2.0f, 2.0f, 0.5f),
                Arguments.of(4.0f, 2.0f, 2.0f, 2.0f, 0.5f),
                Arguments.of(2.0f, 4.0f, 2.0f, 2.0f, 0.5f),
                Arguments.of(1.0f, 4.0f, 2.0f, 2.0f, 0.5f),
                Arguments.of(4.0f, 1.0f, 2.0f, 2.0f, 0.5f),
                Arguments.of(2.0f, 1.0f, 2.0f, 2.0f, 1.0f),
                Arguments.of(1.0f, 2.0f, 2.0f, 2.0f, 1.0f),
                Arguments.of(1.0f, 0.5f, 2.0f, 2.0f, 2.0f),
                Arguments.of(0.5f, 1.0f, 2.0f, 2.0f, 2.0f),

                // Long destination
                Arguments.of(2.0f, 2.0f, 4.0f, 2.0f, 1.0f),
                Arguments.of(1.0f, 1.0f, 4.0f, 2.0f, 2.0f),
                Arguments.of(4.0f, 4.0f, 4.0f, 2.0f, 0.5f),
                Arguments.of(4.0f, 2.0f, 4.0f, 2.0f, 1.0f),
                Arguments.of(2.0f, 4.0f, 4.0f, 2.0f, 0.5f),
                Arguments.of(1.0f, 4.0f, 4.0f, 2.0f, 0.5f),
                Arguments.of(4.0f, 1.0f, 4.0f, 2.0f, 1.0f),
                Arguments.of(2.0f, 1.0f, 4.0f, 2.0f, 2.0f),
                Arguments.of(1.0f, 2.0f, 4.0f, 2.0f, 1.0f),
                Arguments.of(1.0f, 0.5f, 4.0f, 2.0f, 4.0f),
                Arguments.of(0.5f, 1.0f, 4.0f, 2.0f, 2.0f),

                // Tall destination
                Arguments.of(2.0f, 2.0f, 2.0f, 4.0f, 1.0f),
                Arguments.of(1.0f, 1.0f, 2.0f, 4.0f, 2.0f),
                Arguments.of(4.0f, 4.0f, 2.0f, 4.0f, 0.5f),
                Arguments.of(4.0f, 2.0f, 2.0f, 4.0f, 0.5f),
                Arguments.of(2.0f, 4.0f, 2.0f, 4.0f, 1.0f),
                Arguments.of(1.0f, 4.0f, 2.0f, 4.0f, 1.0f),
                Arguments.of(4.0f, 1.0f, 2.0f, 4.0f, 0.5f),
                Arguments.of(2.0f, 1.0f, 2.0f, 4.0f, 1.0f),
                Arguments.of(1.0f, 2.0f, 2.0f, 4.0f, 2.0f),
                Arguments.of(1.0f, 0.5f, 2.0f, 4.0f, 2.0f),
                Arguments.of(0.5f, 1.0f, 2.0f, 4.0f, 4.0f),
            )
        }
    }

    @Test
    fun manhattanDistance() {
        assertEquals(7f, Geometry.manhattanDistance(listOf(1f, 2f), listOf(4f, -2f)), 0.0001f)
        assertEquals(0f, Geometry.manhattanDistance(emptyList(), emptyList()), 0.0001f)
    }

    @Test
    fun euclideanDistance() {
        assertEquals(5f, Geometry.euclideanDistance(listOf(1f, 2f), listOf(4f, -2f)), 0.0001f)
        assertEquals(0f, Geometry.euclideanDistance(emptyList(), emptyList()), 0.0001f)
    }

    @Test
    fun distanceIgnoresExtraDimensions() {
        assertEquals(3f, Geometry.manhattanDistance(listOf(1f, 5f), listOf(4f)), 0.0001f)
        assertEquals(3f, Geometry.euclideanDistance(listOf(4f), listOf(1f, 5f)), 0.0001f)
    }
}

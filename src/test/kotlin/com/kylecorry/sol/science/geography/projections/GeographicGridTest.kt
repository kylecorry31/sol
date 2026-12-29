package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class GeographicGridTest {
    @Test
    fun reuseGridAndOutputAcrossViews() {
        val rows = doubleArrayOf(90.0, 43.0, 0.0, -90.0)
        val columns = doubleArrayOf(-180.0, -90.0, 0.0, 90.0, 180.0)
        val grid = GeographicGrid(rows, columns)
        val output = FloatArray(25) { -1f }
        val views = listOf(
            MercatorProjection(),
            CylindricalEquidistantProjection(3f),
            AzimuthalEquidistantProjection(Coordinate(30.0, 45.0)),
            OrthographicProjection(Coordinate.zero, Vector2(20f, 40f), 500.0),
            OrthographicProjection(Coordinate(75.0, -179.0), Vector2(20f, 40f), 500.0)
        )
        for (view in views) {
            val prepared = view.prepareGrid(grid)
            assertSame(output, prepared.toPixels(1..3, 1..4, output))
            var i = 0
            for (row in 1..3) {
                for (column in 1..4) {
                    val expected = view.toPixels(rows[row], columns[column])
                    assertEquals(expected.x, output[i++])
                    assertEquals(expected.y, output[i++])
                }
            }
            assertEquals(-1f, output.last())
            assertThrows(IllegalArgumentException::class.java) { prepared.toPixels(0..3, 0..4, output) }
        }
    }

    @Test
    fun horizonIncludesTouchingTiles() {
        val view = OrthographicProjection(Coordinate.zero, Vector2(0f, 0f), 1.0)
        val grid = view.prepareGrid(GeographicGrid(doubleArrayOf(40.0, -40.0),
            doubleArrayOf(-180.0, -120.0, -90.0, 120.0)))
        assertFalse(grid.intersectsHemisphere(0, 1, 0, 1))
        assertTrue(grid.intersectsHemisphere(0, 1, 1, 2))
        assertTrue(grid.intersectsHemisphere(0, 1, 1, 3))
    }
}

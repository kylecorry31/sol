package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.science.geology.CoordinateBounds
import com.kylecorry.sol.units.Coordinate
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OrthographicProjectionTest {
    private fun globe(center: Coordinate = Coordinate.zero, resolution: Float = 18000f) =
        OrthographicProjection(center, Vector2(500f, 900f), 6378137.0 / resolution)

    @Test
    fun roundTripAcrossDateLine() {
        val projection = globe(Coordinate(45.0, 179.9), 100f)
        val point = Coordinate(45.1, -179.9)
        val result = projection.toCoordinate(projection.toPixels(point))
        assertEquals(point.latitude, result.latitude, 0.00001)
        assertEquals(point.longitude, result.longitude, 0.00001)
        assertTrue(OrthographicViewport(projection).bounds.contains(point))
    }

    @Test
    fun clipsAtHorizonAndSplitsHiddenSegments() {
        val projection = globe()
        val paths = projection.projectPath(listOf(0.0, 120.0, -120.0, -30.0).map { Coordinate(10.0, it) })
        assertEquals(2, paths.size)
        for (point in listOf(paths.first().last(), paths.last().first())) {
            assertEquals(projection.radius, hypot(point.x - projection.centerPixel.x, point.y - projection.centerPixel.y).toDouble(), 0.001)
        }
        assertTrue(paths.first().size > 2)
    }

    @Test
    fun rejectsFarSideButIncludesHorizonCrossings() {
        val viewport = OrthographicViewport(globe())
        assertFalse(viewport.intersects(CoordinateBounds(10.0, 160.0, -10.0, 120.0)))
        assertTrue(viewport.intersects(CoordinateBounds(10.0, 100.0, -10.0, 80.0)))
        assertFalse(viewport.isVisible(Coordinate(0.0, 180.0)))
        assertTrue(viewport.isVisible(Coordinate.zero))
    }

    @Test
    fun gridMatchesIndividualPoints() {
        val projection = globe()
        val latitudes = doubleArrayOf(90.0, 0.0, -75.0)
        val longitudes = doubleArrayOf(-180.0, -45.0, 120.0)
        val grid = projection.toPixelsGrid(latitudes, longitudes)
        var i = 0
        for (latitude in latitudes) {
            for (longitude in longitudes) {
                val point = projection.toPixels(latitude, longitude)
                assertEquals(point.x, grid[i++])
                assertEquals(point.y, grid[i++])
            }
        }
    }

    @Test
    fun foreshorteningMatchesProjectedDistances() {
        val projection = globe()
        for (location in listOf(Coordinate(0.0, 60.0), Coordinate(-45.0, 0.0), Coordinate(30.0, -50.0))) {
            val anchor = projection.toPixels(location)
            val foreshortening = checkNotNull(projection.getForeshortening(anchor))
            val radial = Math.toRadians(foreshortening.angle.toDouble())
            val dx = anchor.x - projection.centerPixel.x
            val dy = anchor.y - projection.centerPixel.y
            assertEquals(0.0, dx * sin(radial) - dy * cos(radial), 0.001)
            assertTrue(dx * cos(radial) + dy * sin(radial) > 0)
            val angleFromCenter = acos(cos(Math.toRadians(location.latitude)) * cos(Math.toRadians(location.longitude)))
            assertEquals(cos(angleFromCenter), foreshortening.scale.toDouble(), 0.00001)
        }
    }

    @Test
    fun foreshorteningOnlyExistsOnTheDisk() {
        val projection = globe()
        val radius = projection.radius.toFloat()
        assertEquals(1f, projection.getForeshortening(projection.centerPixel)?.scale)
        assertNotNull(projection.getForeshortening(Vector2(500f + radius - 1, 900f)))
        assertNull(projection.getForeshortening(Vector2(500f + radius + 1, 900f)))
    }
}

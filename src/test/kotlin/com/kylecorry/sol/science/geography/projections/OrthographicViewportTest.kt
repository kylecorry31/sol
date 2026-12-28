package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.science.geology.CoordinateBounds
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OrthographicViewportTest {
    private fun viewport(center: Coordinate, resolution: Float, azimuth: Float = 0f) = OrthographicViewport(
        OrthographicProjection(center, Vector2(500f, 900f), 6378137.0 / resolution),
        azimuth
    )

    @Test
    fun visibleRegionsCoverRotatedAndPolarViews() {
        for (center in listOf(Coordinate(60.0, 179.0), Coordinate(-82.0, -35.0))) {
            for (azimuth in listOf(0f, 45f, 90f)) {
                val viewport = viewport(center, 2000f, azimuth)
                for (latitude in -90..90 step 2) {
                    for (longitude in -180..180 step 3) {
                        val point = Coordinate(latitude.toDouble(), longitude.toDouble())
                        if (!viewport.isVisible(point)) continue
                        assertTrue(viewport.visibleRegions.any { it.contains(point) }, "$center $azimuth $point")
                    }
                }
            }
        }
    }

    @Test
    fun visibleRegionsExcludeTheFarSide() {
        val regions = viewport(Coordinate.zero, 18000f).visibleRegions
        assertFalse(regions.any { it.contains(Coordinate(0.0, 180.0)) })
    }

    @Test
    fun nearlyFlatViewsHaveOneRegion() {
        val viewport = viewport(Coordinate(45.0, 179.99), 10f)
        assertTrue(viewport.nearlyFlat)
        assertEquals(listOf(viewport.bounds), viewport.visibleRegions)
    }
}

package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Test

class MapProjectionGridTest {
    private val projections = listOf<IMapProjection>(
        MercatorProjection(3f),
        CylindricalEquidistantProjection(3f),
        AzimuthalEquidistantProjection(Coordinate(30.0, 45.0)),
    )

    @Test
    fun gridMatchesIndividualPoints() {
        val latitudes = doubleArrayOf(90.0, 0.0, -75.0)
        val longitudes = doubleArrayOf(-180.0, -45.0, 120.0, 180.0)
        for (projection in projections) {
            val expected = latitudes.flatMap { latitude ->
                longitudes.flatMap { longitude ->
                    val pixel = projection.toPixels(latitude, longitude)
                    listOf(pixel.x, pixel.y)
                }
            }
            assertArrayEquals(expected.toFloatArray(), projection.toPixelsGrid(latitudes, longitudes))
        }
    }

    @Test
    fun emptyAxisProducesEmptyGrid() {
        for (projection in projections) {
            assertArrayEquals(floatArrayOf(), projection.toPixelsGrid(doubleArrayOf(), doubleArrayOf(1.0)))
            assertArrayEquals(floatArrayOf(), projection.toPixelsGrid(doubleArrayOf(1.0), doubleArrayOf()))
        }
    }
}

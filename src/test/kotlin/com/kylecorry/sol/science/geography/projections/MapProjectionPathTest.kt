package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MapProjectionPathTest {
    @Test
    fun defaultProjectionPreservesPointOrderInOneSegment() {
        val projection: IMapProjection = MercatorProjection(3f)
        val points = listOf(Coordinate.zero, Coordinate(45.0, 30.0), Coordinate(-15.0, 60.0))
        assertEquals(listOf(points.map { projection.toPixels(it) }), projection.projectPath(points))
    }
}

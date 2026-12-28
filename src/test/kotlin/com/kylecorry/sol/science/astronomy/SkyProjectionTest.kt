package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SkyProjectionTest {
    @Test
    fun projectsNorthUpAndEastRight() {
        val projection = SkyProjection(Coordinate.zero, 12000000.0, 500.0)
        fun pixel(azimuth: Float, altitude: Float) = projection.toPixels(
            SkyProjection.Body(CelestialObservation(Bearing.from(azimuth), altitude))
        )
        assertEquals(-500f, pixel(0f, -45f)!!.y, 0.001f)
        assertEquals(500f, pixel(90f, -45f)!!.x, 0.001f)
        assertNull(pixel(0f, 45f))
    }
}

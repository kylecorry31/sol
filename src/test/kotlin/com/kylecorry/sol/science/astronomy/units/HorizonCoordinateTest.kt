package com.kylecorry.sol.science.astronomy.units

import com.kylecorry.sol.units.Distance
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class HorizonCoordinateTest {

    @Test
    fun toEquatorial() {
        val horizon = HorizonCoordinate(115.0, 40.0)
        val latitude = 38.0
        val siderealTime = GreenwichSiderealTime(0.0)

        val equatorial = horizon.toEquatorial(siderealTime, latitude)

        assertEquals(21.031560, equatorial.getHourAngle(siderealTime), 0.00001)
        assertEquals(8.084044, equatorial.declination, 0.00001)
    }

    @Test
    fun fromEquatorial() {
        val siderealTime = GreenwichSiderealTime(0.0)
        val equatorial = EquatorialCoordinate.fromHourAngle(-0.508333, 16.495833, siderealTime)
        val latitude = 25.0

        val horizon = HorizonCoordinate.fromEquatorial(equatorial, siderealTime, latitude)

        assertEquals(80.525393, horizon.azimuth, 0.00001)
        assertEquals(-20.577738, horizon.altitude, 0.00001)
    }

    @Test
    fun lunarParallaxAtEclipseMaximum() {
        // Swiss Ephemeris, 2000-12-25 16:52:10.3 UTC at 40 N, 100 W, sea level, without refraction.
        val horizon = HorizonCoordinate.fromEquatorial(
            EquatorialCoordinate(-22.32383668, 274.31303589),
            GreenwichSiderealTime(23.1697824675).atLongitude(-100.0),
            40.0,
            Distance.kilometers(403162.65f)
        )

        assertEquals(153.11854, horizon.azimuth, 0.0001)
        assertEquals(22.02580, horizon.altitude, 0.0001)
    }
}

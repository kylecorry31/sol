package com.kylecorry.sol.science.astronomy.units

import com.kylecorry.sol.math.MathExtensions.toDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import com.kylecorry.sol.science.astronomy.Astronomy
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.asin

class ObserverLatitudeTest {

    @ParameterizedTest
    @CsvSource(
        // JPL Horizons, topocentric and airless. It uses UT1, which can turn the sky by 0.004 degrees.
        "2015-02-15T00:00:00Z, 0, 0, -76.671319, -34.983404",
        "2025-03-29T10:28:44Z, 42, -70, -0.575958, -0.531328"
    )
    fun getSinAltitude(time: String, latitude: Double, longitude: Double, sunAltitude: Double, moonAltitude: Double) {
        val date = ZonedDateTime.parse(time)
        val observer = ObserverLatitude(latitude)
        val sinLongitude = sinDegrees(longitude)
        val cosLongitude = cosDegrees(longitude)
        val sun = observer.getSinAltitude(Astronomy.getSunECEF(date), sinLongitude, cosLongitude)
        val moon = observer.getSinAltitude(Astronomy.getMoonECEF(date), sinLongitude, cosLongitude)
        assertEquals(sunAltitude, asin(sun).toDegrees(), 0.005)
        assertEquals(moonAltitude, asin(moon).toDegrees(), 0.005)
    }

    @Test
    fun sinAltitudeMatchesPositionsWithParallax() {
        forEachTimeAndPlace { time, location ->
            val sun = Astronomy.getSunPosition(time, location, withParallax = true)
            val moon = Astronomy.getMoonPosition(time, location, withParallax = true)
            val observer = ObserverLatitude(location.latitude)
            val sinLongitude = sinDegrees(location.longitude)
            val cosLongitude = cosDegrees(location.longitude)
            assertEquals(
                sinDegrees(sun.altitude.toDouble()),
                observer.getSinAltitude(Astronomy.getSunECEF(time), sinLongitude, cosLongitude),
                0.00001
            )
            assertEquals(
                sinDegrees(moon.altitude.toDouble()),
                observer.getSinAltitude(Astronomy.getMoonECEF(time), sinLongitude, cosLongitude),
                0.00001
            )
        }
    }

    @Test
    fun refractedHorizonMatchesMoonUp() {
        forEachTimeAndPlace { time, location ->
            val angle = ObserverLatitude(location.latitude).getSinAltitude(
                Astronomy.getMoonECEF(time),
                sinDegrees(location.longitude),
                cosDegrees(location.longitude)
            ) - ObserverLatitude.SIN_REFRACTED_HORIZON
            if (angle !in -0.0001..0.0001) {
                assertEquals(Astronomy.isMoonUp(time, location, true, true), angle > 0)
            }
        }
    }

    private fun forEachTimeAndPlace(action: (ZonedDateTime, Coordinate) -> Unit) {
        val start = ZonedDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC)
        for (step in 0L..30L) {
            for (latitude in -85..85 step 17) {
                for (longitude in -180..180 step 45) {
                    action(start.plusHours(step * 149), Coordinate(latitude.toDouble(), longitude.toDouble()))
                }
            }
        }
    }
}

package com.kylecorry.sol.science.astronomy.eclipse.solar

import com.kylecorry.sol.math.MathExtensions.toDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import com.kylecorry.sol.science.astronomy.units.ObserverLatitude
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.ZoneOffset
import java.time.ZonedDateTime

class SolarEclipseObserverTest {
    private val total = ZonedDateTime.of(2024, 4, 8, 18, 18, 0, 0, ZoneOffset.UTC)
    private val annular = ZonedDateTime.of(2023, 10, 14, 18, 0, 0, 0, ZoneOffset.UTC)

    // https://eclipse.gsfc.nasa.gov/SEpath/SEpath2001/SE2024Apr08Tpath.html
    @ParameterizedTest
    @CsvSource(
        "2024-04-08T16:54:00Z, -0.4850, -133.6583",
        "2024-04-08T17:38:00Z, 13.8567, -114.7867",
        "2024-04-08T18:28:00Z, 28.3267, -101.1050",
        "2024-04-08T19:18:00Z, 42.2633, -80.2900"
    )
    fun sunAndMoonAreAlignedOnTheCentralLine(time: String, latitude: Double, longitude: Double) {
        val observer = SolarEclipseObserver(checkNotNull(SolarEclipseTrack.at(ZonedDateTime.parse(time))))
        observer.moveTo(Coordinate(latitude, longitude))
        assertEquals(0.0, observer.getSmallestSeparation().toDegrees(), 0.002)
        assertEquals(1.0, observer.getObscuration(), 0.0001)
    }

    @Test
    fun peakObscurationIsTheMostWhileTheSunIsUp() {
        for (time in listOf(total, annular)) {
            val observer = SolarEclipseObserver(checkNotNull(SolarEclipseTrack.between(time.minusDays(1), time)))
            val moments = (-12000L..12000L step 15).mapNotNull { seconds ->
                SolarEclipseTrack.at(time.plusSeconds(seconds))?.let { SolarEclipseObserver(it) }
            }
            forEachPlace { location ->
                observer.moveTo(location)
                val expected = moments.maxOf {
                    it.moveTo(location)
                    val obscuration = it.getObscuration()
                    if (it.sunAboveHorizon >= 0) obscuration else 0.0
                }
                assertEquals(expected, observer.getPeakObscuration(), 0.006, "$time $location")
            }
        }
    }

    @Test
    fun peakObscurationDoesNotDependOnTheLastLocation() {
        val track = checkNotNull(SolarEclipseTrack.between(total.minusHours(12), total.plusHours(12)))
        val observer = SolarEclipseObserver(track)
        forEachPlace { location ->
            observer.moveTo(Coordinate(-location.latitude, -location.longitude))
            observer.getPeakObscuration()
            observer.moveTo(location)
            val actual = observer.getPeakObscuration()
            val fresh = SolarEclipseObserver(track)
            fresh.moveTo(location)
            assertEquals(fresh.getPeakObscuration(), actual, 0.0001, "$location")
        }
    }

    @Test
    fun noTrackWithoutAnEclipse() {
        assertNull(SolarEclipseTrack.at(total.plusDays(1)))
        assertNull(SolarEclipseTrack.between(total.plusDays(3), total.plusDays(4)))
        assertThrows(IllegalArgumentException::class.java) { SolarEclipseTrack.between(total, total.plusDays(21)) }
    }

    private fun SolarEclipseObserver.moveTo(location: Coordinate) {
        moveTo(
            ObserverLatitude(location.latitude),
            sinDegrees(location.longitude),
            cosDegrees(location.longitude)
        )
    }

    private fun forEachPlace(action: (Coordinate) -> Unit) {
        for (latitude in -80..80 step 5) {
            for (longitude in -180..175 step 5) {
                action(Coordinate(latitude.toDouble(), longitude.toDouble()))
            }
        }
    }
}

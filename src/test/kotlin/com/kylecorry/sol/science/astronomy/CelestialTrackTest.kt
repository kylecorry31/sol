package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.time.Time.rangeAround
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class CelestialTrackTest {

    private val start = Instant.parse("2025-12-26T00:00:00Z")
    private val track = CelestialTrack(
        start,
        Duration.ofMinutes(10),
        listOf(observation(340f, -10f), observation(350f, 0f), observation(10f, 20f))
    )

    @ParameterizedTest
    @CsvSource(
        "0, 340, -10",
        "5, 345, -5",
        "10, 350, 0",
        "15, 0, 10",
        "20, 10, 20",
        // Outside of the track
        "-30, 340, -10",
        "60, 10, 20"
    )
    fun getPosition(minutes: Long, azimuth: Float, altitude: Float) {
        assertPosition(azimuth, altitude, track.getPosition(minutesAfterStart(minutes)))
    }

    @Test
    fun observesAtEveryInterval() {
        val zonedStart = start.atZone(ZoneOffset.UTC)

        val track = CelestialTrack.from(zonedStart, zonedStart.plusMinutes(25), Duration.ofMinutes(10)) {
            observation(0f, it.minute.toFloat())
        }

        assertPosition(0f, 15f, track.getPosition(minutesAfterStart(15)))
        assertPosition(0f, 20f, track.getPosition(minutesAfterStart(25)))
    }

    @Test
    fun getPath() {
        val path = track.getPath(Range(minutesAfterStart(5), minutesAfterStart(20)))

        assertEquals(3, path.size)
        assertPosition(345f, -5f, path[0])
        assertPosition(0f, 10f, path[1])
        assertPosition(10f, 20f, path[2])
    }

    @Test
    fun getClosedPath() {
        val location = Coordinate(42.36, -71.06)
        val interval = Duration.ofMinutes(20)
        val moon = CelestialTrack(
            start,
            interval,
            (0L..216L).map {
                val time = start.plus(interval.multipliedBy(it)).atZone(ZoneOffset.UTC)
                Astronomy.getMoonPosition(time, location)
            }
        )
        val period = start.plus(Duration.ofHours(36)).rangeAround(Duration.ofMinutes(1490))

        val path = moon.getPath(period)
        val closed = moon.getClosedPath(period)

        assertTrue(getDistance(path.first(), path.last()) > 1f)
        assertEquals(0f, getDistance(closed.first(), closed.last()), 0.1f)
        assertEquals(path.size, closed.size)
        assertEquals(path[path.size / 2], closed[closed.size / 2])
        assertTrue(closed.zipWithNext(::getDistance).all { it < 6f })
    }

    private fun observation(azimuth: Float, altitude: Float): CelestialObservation {
        return CelestialObservation(Bearing.from(azimuth), altitude)
    }

    private fun minutesAfterStart(minutes: Long): Instant {
        return start.plus(Duration.ofMinutes(minutes))
    }

    private fun assertPosition(azimuth: Float, altitude: Float, actual: CelestialObservation) {
        assertEquals(0f, Trigonometry.deltaAngle(azimuth, actual.azimuth.value), 0.01f)
        assertEquals(altitude, actual.altitude, 0.01f)
    }

    private fun getDistance(a: CelestialObservation, b: CelestialObservation): Float {
        return Trigonometry.getAngularDistance(a.azimuth.value, a.altitude, b.azimuth.value, b.altitude)
    }
}

package com.kylecorry.sol.science.astronomy.stars

import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.science.astronomy.Astronomy
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.ZoneOffset
import java.time.ZonedDateTime

class StarFieldTest {

    @ParameterizedTest
    @CsvSource("42.36, -71.06", "0, -71.06", "-41.3, 174.8", "78.2, 15.6")
    fun getPositions(latitude: Double, longitude: Double) {
        val location = Coordinate(latitude, longitude)
        val start = ZonedDateTime.of(2025, 12, 26, 0, 0, 0, 0, ZoneOffset.UTC)
        val field = StarField(
            location,
            start.toInstant(),
            STAR_CATALOG.map { Astronomy.getStarPosition(it, start, location) }
        )

        for (hours in listOf(-20L, 0L, 7L, 40L)) {
            val time = start.plusHours(hours)
            val positions = field.getPositions(time.toInstant())
            assertEquals(STAR_CATALOG.size, positions.size)
            STAR_CATALOG.zip(positions).forEach { (star, actual) ->
                val expected = Astronomy.getStarPosition(star, time, location)
                val error = Trigonometry.getAngularDistance(
                    expected.azimuth.value,
                    expected.altitude,
                    actual.azimuth.value,
                    actual.altitude
                )
                assertEquals(0f, error, 0.2f)
            }
        }
    }
}

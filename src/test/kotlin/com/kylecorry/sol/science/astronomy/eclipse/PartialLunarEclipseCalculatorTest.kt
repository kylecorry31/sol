package com.kylecorry.sol.science.astronomy.eclipse

import com.kylecorry.sol.science.astronomy.eclipse.lunar.PartialLunarEclipseCalculator
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.tests.assertDate
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.*

class PartialLunarEclipseCalculatorTest {

    @Test
    fun skipsEclipseWhenMoonRisesAfterEclipseEnds() {
        val calculator = PartialLunarEclipseCalculator()
        val date = ZonedDateTime.of(LocalDateTime.of(2030, 6, 15, 0, 0), ZoneId.of("UTC"))
        val location = Coordinate(20.0, -17.0)

        var eclipse: Eclipse? = null
        assertDoesNotThrow {
            eclipse = calculator.getNextEclipse(date.toInstant(), location)
        }

        // The June 15 eclipse ends before the Moon rises at this location, so it must be skipped.
        assertTrue(eclipse!!.start.isAfter(Instant.parse("2030-07-01T00:00:00Z")))
    }

    @Test
    fun canGetNextEclipse() {
        val calculator = PartialLunarEclipseCalculator()
        val date = ZonedDateTime.of(LocalDateTime.of(2021, 8, 29, 0, 0), ZoneId.of("UTC"))
        val location = Coordinate(42.0, -70.0)

        val actual = calculator.getNextEclipse(date.toInstant(), location)

        assertDate(
            ZonedDateTime.of(LocalDateTime.of(2021, 11, 19, 7, 18, 41), ZoneId.of("UTC")),
            actual!!.start.atZone(ZoneId.of("UTC")),
            Duration.ofMinutes(2)
        )

        assertDate(
            ZonedDateTime.of(LocalDateTime.of(2021, 11, 19, 10, 47), ZoneId.of("UTC")),
            actual.end.atZone(ZoneId.of("UTC")),
            Duration.ofMinutes(2)
        )
    }

    @Test
    fun canGetNextEclipseOnDateOfEclipse() {
        val calculator = PartialLunarEclipseCalculator()
        val date = ZonedDateTime.of(LocalDateTime.of(2021, 11, 19, 12, 0), ZoneId.of("UTC"))
        val location = Coordinate(42.0, -70.0)

        val actual = calculator.getNextEclipse(date.toInstant(), location)

        assertDate(
            ZonedDateTime.of(LocalDateTime.of(2022, Month.MAY, 16, 2, 27), ZoneId.of("UTC")),
            actual!!.start.atZone(ZoneId.of("UTC")),
            Duration.ofMinutes(2)
        )

        assertDate(
            ZonedDateTime.of(LocalDateTime.of(2022, Month.MAY, 16, 5, 55), ZoneId.of("UTC")),
            actual.end.atZone(ZoneId.of("UTC")),
            Duration.ofMinutes(2)
        )
    }

    @Test
    fun skipsEclipseIfNotVisible() {
        val calculator = PartialLunarEclipseCalculator()
        val date = ZonedDateTime.of(LocalDateTime.of(2021, 11, 1, 0, 0), ZoneId.of("UTC"))
        val location = Coordinate(6.0, 22.0)

        val actual = calculator.getNextEclipse(date.toInstant(), location)

        assertDate(
            ZonedDateTime.of(LocalDateTime.of(2022, Month.MAY, 16, 2, 27), ZoneId.of("UTC")),
            actual!!.start.atZone(ZoneId.of("UTC")),
            Duration.ofMinutes(2)
        )

        assertDate(
            ZonedDateTime.of(LocalDateTime.of(2022, Month.MAY, 16, 4, 19), ZoneId.of("UTC")),
            actual.end.atZone(ZoneId.of("UTC")),
            Duration.ofMinutes(2)
        )
    }


}

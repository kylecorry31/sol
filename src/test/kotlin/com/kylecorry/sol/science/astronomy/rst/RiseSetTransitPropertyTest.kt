package com.kylecorry.sol.science.astronomy.rst

import com.kylecorry.lynx.anyElement
import com.kylecorry.lynx.anyLong
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.assume
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.science.astronomy.AstroUtils
import com.kylecorry.sol.science.astronomy.RiseSetTransitTimes
import com.kylecorry.sol.science.astronomy.locators.ICelestialLocator
import com.kylecorry.sol.science.astronomy.locators.Moon
import com.kylecorry.sol.science.astronomy.locators.StarLocator
import com.kylecorry.sol.science.astronomy.locators.Sun
import com.kylecorry.sol.science.astronomy.stars.STAR_CATALOG
import com.kylecorry.sol.science.astronomy.units.toUniversalTime
import com.kylecorry.sol.tests.anyCoordinate
import com.kylecorry.sol.time.Time
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * When the sun, moon, and stars rise, transit, and set.
 * Generated: a body, a date from 1990 to 2050, and a location within 55 degrees of the equator.
 */
class RiseSetTransitPropertyTest {

    private class Case(
        val name: String,
        val locator: ICelestialLocator,
        val standardAltitude: Double,
        val date: ZonedDateTime,
        val location: Coordinate
    ) {
        override fun toString() = "$name at $location on $date"

        fun altitude(time: ZonedDateTime): Float {
            return AstroUtils.getAltitude(locator, time.toUniversalTime(), location)
        }

        fun calculate(calculator: IRiseSetTransitTimeCalculator): RiseSetTransitTimes {
            return calculator.calculate(locator, date, location, standardAltitude)
        }
    }

    // Locations are away from the polar circles
    private fun anyCase() = anyValue {
        val location = anyCoordinate(maxLatitude = 55.0).value
        val date = LocalDate.of(1990, 1, 1).plusDays(anyLong(0, 365L * 60).value)
            .atStartOfDay(Time.getApproximateTimeZone(location))
        when (anyOf("Sun", "Moon", "Star").value) {
            "Sun" -> Case("Sun", Sun(), anyOf(-0.8333, -6.0, -12.0, -18.0).value, date, location)
            "Moon" -> Case("Moon", Moon(), 0.125, date, location)
            else -> {
                val star = anyElement(STAR_CATALOG).value
                Case(star.name, StarLocator(star), 0.0, date, location)
            }
        }
    }

    /**
     * How closely a calculator's events must match the altitude
     * @param horizon the degrees the altitude may be from the standard altitude at rise and set
     * @param peakMinutes the minutes transit may be from the highest altitude
     */
    private class Precision(val horizon: Double, val peakMinutes: Long)

    // Newton's transit is when the body crosses the meridian, which isn't quite the highest point for the moon
    private fun newtonsPrecision(case: Case): Precision {
        return if (case.name == "Moon") Precision(0.06, 8) else Precision(0.01, 1)
    }

    // The search is precise to a minute, in which the altitude changes by up to 0.25 degrees
    private val searchPrecision = Precision(0.25, 1)

    // Uses the search when Newton's method finds nothing
    private fun robustPrecision(case: Case) = Precision(searchPrecision.horizon, newtonsPrecision(case).peakMinutes)

    // Checks every event which was found, so it passes when there are none
    private fun eventsMatchTheAltitude(case: Case, times: RiseSetTransitTimes, precision: Precision): Boolean {
        return isOnDate(case, times) && isRising(case, times.rise, precision) &&
            isSetting(case, times.set, precision) && isHighest(case, times.transit, precision)
    }

    // The search is precise to a minute, so an event near midnight may land just outside the day
    private fun isOnDate(case: Case, times: RiseSetTransitTimes): Boolean {
        return listOfNotNull(times.rise, times.transit, times.set).all {
            it >= case.date.minusMinutes(1) && it <= case.date.plusDays(1).plusMinutes(1)
        }
    }

    private fun isAtHorizon(case: Case, time: ZonedDateTime, precision: Precision): Boolean {
        return abs(case.altitude(time) - case.standardAltitude) < precision.horizon
    }

    private fun altitudeChange(case: Case, time: ZonedDateTime): Float {
        val margin = Duration.ofMinutes(10)
        return case.altitude(time.plus(margin)) - case.altitude(time.minus(margin))
    }

    private fun isRising(case: Case, rise: ZonedDateTime?, precision: Precision): Boolean {
        return rise == null || isAtHorizon(case, rise, precision) && altitudeChange(case, rise) > 0
    }

    private fun isSetting(case: Case, set: ZonedDateTime?, precision: Precision): Boolean {
        return set == null || isAtHorizon(case, set, precision) && altitudeChange(case, set) < 0
    }

    // Near the poles the altitude barely changes, so many times are as good as the highest
    private fun isHighest(case: Case, transit: ZonedDateTime?, precision: Precision): Boolean {
        if (transit == null) return true
        val nearby = (-30L..30).map { it to case.altitude(transit.plusMinutes(it)) }
        val (minutes, highest) = nearby.maxBy { it.second }
        return abs(minutes) <= precision.peakMinutes || highest - case.altitude(transit) < 0.001
    }

    // There can be two of an event in a day, just after it starts and just before it ends, and each calculator may
    // pick either. Events which only one calculator found are not checked.
    private fun isClose(a: ZonedDateTime?, b: ZonedDateTime?, minutes: Long): Boolean {
        return a == null || b == null || Duration.between(a, b).abs().let {
            it <= Duration.ofMinutes(minutes) || it >= Duration.ofHours(23)
        }
    }

    // Altitude above the standard altitude every 10 minutes, keeping away from midnight, where an event could
    // belong to either day
    private fun altitudes(case: Case): List<Double> {
        return (3..141).map { case.altitude(case.date.plusMinutes(it * 10L)) - case.standardAltitude }
    }

    @Test
    fun `Newton's events match the altitude`() {
        checkThat(anyCase()).satisfies {
            eventsMatchTheAltitude(it, it.calculate(NewtonsRiseSetTransitTimeCalculator()), newtonsPrecision(it))
        }
    }

    // A past bug: the sun is below -12 degrees for half an hour just after midnight
    @Test
    fun `Newton's rise is not the set when the sun barely dips below`() {
        val location = Coordinate(-55.0, -155.8099822)
        val date = LocalDate.of(2013, 12, 10).atStartOfDay(Time.getApproximateTimeZone(location))
        val case = Case("Sun", Sun(), -12.0, date, location)
        val times = case.calculate(NewtonsRiseSetTransitTimeCalculator())
        assertTrue(eventsMatchTheAltitude(case, times, newtonsPrecision(case)))
    }

    @Test
    fun `search events match the altitude`() {
        checkThat(anyCase()).satisfies {
            eventsMatchTheAltitude(it, it.calculate(SearchRiseSetTransitTimeCalculator()), searchPrecision)
        }
    }

    @Test
    fun `robust events match the altitude`() {
        checkThat(anyCase()).satisfies {
            eventsMatchTheAltitude(it, it.calculate(RobustRiseSetTransitTimeCalculator()), robustPrecision(it))
        }
    }

    // Newton's transit is when the body crosses the meridian, while the search finds the highest altitude, which
    // differs by a few minutes for the moon
    @Test
    fun `calculators agree on the event times`() {
        checkThat(anyCase()).satisfies {
            val newtons = it.calculate(NewtonsRiseSetTransitTimeCalculator())
            val search = it.calculate(SearchRiseSetTransitTimeCalculator())
            isClose(newtons.rise, search.rise, 5) && isClose(newtons.transit, search.transit, 15) &&
                isClose(newtons.set, search.set, 5)
        }
    }

    @Test
    fun `a rise is reported when it crosses above the horizon`() {
        checkThat(anyCase()).satisfies { case ->
            val times = case.calculate(RobustRiseSetTransitTimeCalculator())
            val rises = altitudes(case).zipWithNext().any { (a, b) -> a < -0.5 && b > 0.5 || a < 0 && b >= 0 }
            assume(rises)
            times.rise != null
        }
    }

    @Test
    fun `a set is reported when it crosses below the horizon`() {
        checkThat(anyCase()).satisfies { case ->
            val times = case.calculate(RobustRiseSetTransitTimeCalculator())
            val sets = altitudes(case).zipWithNext().any { (a, b) -> a >= 0 && b < 0 }
            assume(sets)
            times.set != null
        }
    }

    // Only peaks clearly above the horizon are checked
    @Test
    fun `a transit is reported when it peaks above the horizon`() {
        checkThat(anyCase()).satisfies { case ->
            val times = case.calculate(RobustRiseSetTransitTimeCalculator())
            val peaks = altitudes(case).windowed(3).any { (a, b, c) -> b > 0.5 && b > a && b > c }
            assume(peaks)
            times.transit != null
        }
    }
}

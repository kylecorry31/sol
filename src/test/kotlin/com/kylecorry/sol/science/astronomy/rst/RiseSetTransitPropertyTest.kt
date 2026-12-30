package com.kylecorry.sol.science.astronomy.rst

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeDouble
import com.kylecorry.lynx.edgeLong
import com.kylecorry.sol.science.astronomy.AstroUtils
import com.kylecorry.sol.science.astronomy.RiseSetTransitTimes
import com.kylecorry.sol.science.astronomy.locators.ICelestialLocator
import com.kylecorry.sol.science.astronomy.locators.Moon
import com.kylecorry.sol.science.astronomy.locators.StarLocator
import com.kylecorry.sol.science.astronomy.locators.Sun
import com.kylecorry.sol.science.astronomy.stars.STAR_CATALOG
import com.kylecorry.sol.science.astronomy.units.toUniversalTime
import com.kylecorry.sol.time.Time
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.random.Random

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

    // Away from the polar circles
    private fun Random.case(): Case {
        val location = Coordinate(edgeDouble(-55.0, 55.0), edgeDouble(-180.0, 180.0))
        val date = LocalDate.of(1990, 1, 1).plusDays(edgeLong(0L..365L * 60))
            .atStartOfDay(Time.getApproximateTimeZone(location))
        return when (nextInt(3)) {
            0 -> Case("Sun", Sun(), listOf(-0.8333, -6.0, -12.0, -18.0).random(this), date, location)
            1 -> Case("Moon", Moon(), 0.125, date, location)
            else -> {
                val star = STAR_CATALOG.random(this)
                Case(star.name, StarLocator(star), 0.0, date, location)
            }
        }
    }

    private fun eventsMatchTheAltitude(case: Case, times: RiseSetTransitTimes): Boolean {
        val margin = Duration.ofMinutes(10)
        val isAtHorizon = { time: ZonedDateTime -> abs(case.altitude(time) - case.standardAltitude) < 0.5 }
        // The search is precise to a minute, so an event near midnight may land just outside the day
        val isOnDate = listOfNotNull(times.rise, times.transit, times.set).all {
            it >= case.date.minusMinutes(1) && it <= case.date.plusDays(1).plusMinutes(1)
        }
        val rises = times.rise?.let {
            isAtHorizon(it) && case.altitude(it.minus(margin)) < case.altitude(it.plus(margin))
        } ?: true
        val sets = times.set?.let {
            isAtHorizon(it) && case.altitude(it.minus(margin)) > case.altitude(it.plus(margin))
        } ?: true
        val peaks = times.transit?.let {
            val peak = case.altitude(it)
            peak + 0.05 >= case.altitude(it.minus(margin)) && peak + 0.05 >= case.altitude(it.plus(margin))
        } ?: true
        return isOnDate && rises && sets && peaks
    }

    @Test
    fun newtonsEventsMatchTheAltitude() {
        checkProperty(1000, seed = 1, generate = { case() }) {
            eventsMatchTheAltitude(it, it.calculate(NewtonsRiseSetTransitTimeCalculator()))
        }
    }

    @Test
    fun newtonsRiseIsNotTheSetWhenTheSunBarelyDipsBelow() {
        // The sun is below -12 degrees for half an hour just after midnight
        val location = Coordinate(-55.0, -155.8099822)
        val date = LocalDate.of(2013, 12, 10).atStartOfDay(Time.getApproximateTimeZone(location))
        val case = Case("Sun", Sun(), -12.0, date, location)
        assertTrue(eventsMatchTheAltitude(case, case.calculate(NewtonsRiseSetTransitTimeCalculator())))
    }

    @Test
    fun searchEventsMatchTheAltitude() {
        checkProperty(300, seed = 1, generate = { case() }) {
            eventsMatchTheAltitude(it, it.calculate(SearchRiseSetTransitTimeCalculator()))
        }
    }

    @Test
    fun calculatorsAgree() {
        val isClose = { a: ZonedDateTime?, b: ZonedDateTime?, minutes: Long ->
            // There can be two of an event in a day, just after it starts and just before it ends, and each
            // calculator may pick either
            a == null || b == null || Duration.between(a, b).abs().let {
                it <= Duration.ofMinutes(minutes) || it >= Duration.ofHours(23)
            }
        }
        checkProperty(300, seed = 1, generate = { case() }) {
            val newtons = it.calculate(NewtonsRiseSetTransitTimeCalculator())
            val search = it.calculate(SearchRiseSetTransitTimeCalculator())
            // Newton's transit is when the body crosses the meridian, while the search finds the highest altitude,
            // which differs by a few minutes for the moon
            isClose(newtons.rise, search.rise, 5) && isClose(newtons.transit, search.transit, 15) &&
                isClose(newtons.set, search.set, 5)
        }
    }

    @Test
    fun everyHorizonCrossingIsReported() {
        checkProperty(300, seed = 1, generate = { case() }) { case ->
            val times = case.calculate(RobustRiseSetTransitTimeCalculator())
            // Keep away from midnight, where an event could belong to either day
            val altitudes = (3..141).map { case.altitude(case.date.plusMinutes(it * 10L)) - case.standardAltitude }
            val crossings = altitudes.zipWithNext()
            val rises = crossings.any { (a, b) -> a < -0.5 && b > 0.5 || a < 0 && b >= 0 }
            val sets = crossings.any { (a, b) -> a >= 0 && b < 0 }
            (!rises || times.rise != null) && (!sets || times.set != null)
        }
    }
}

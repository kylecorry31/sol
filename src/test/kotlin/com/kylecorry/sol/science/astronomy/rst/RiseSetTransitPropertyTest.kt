package com.kylecorry.sol.science.astronomy.rst

import com.kylecorry.lynx.checkProperty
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
        val location = Coordinate(nextDouble(-55.0, 55.0), nextDouble(-180.0, 180.0))
        val date = LocalDate.of(1990, 1, 1).plusDays(nextLong(0, 365L * 60))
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
        checkProperty(3000, seed = 1, generate = { case() }) {
            eventsMatchTheAltitude(it, it.calculate(NewtonsRiseSetTransitTimeCalculator()))
        }
    }
}

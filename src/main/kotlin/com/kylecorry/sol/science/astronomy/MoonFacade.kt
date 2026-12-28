package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.math.Vector3Precise
import com.kylecorry.sol.science.astronomy.locators.Moon
import com.kylecorry.sol.science.astronomy.moon.MoonPhase
import com.kylecorry.sol.science.astronomy.moon.MoonTruePhase
import com.kylecorry.sol.science.astronomy.rst.RobustRiseSetTransitTimeCalculator
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.science.astronomy.units.toUniversalTime
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import com.kylecorry.sol.units.DistanceUnits
import java.time.Duration
import java.time.ZonedDateTime

internal object MoonFacade {
    private const val STANDARD_ALTITUDE = 0.125
    private val moon = Moon()
    private val riseSetTransitCalculator = RobustRiseSetTransitTimeCalculator()

    fun getMoonEvents(
        date: ZonedDateTime,
        location: Coordinate
    ): RiseSetTransitTimes {
        return riseSetTransitCalculator.calculate(
            moon,
            date,
            location,
            STANDARD_ALTITUDE
        )
    }

    fun getMoonAltitude(
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): Float {
        return AstroUtils.getAltitude(
            moon,
            time.toUniversalTime(),
            location,
            withRefraction,
            withParallax
        )
    }

    fun getMoonPosition(
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): CelestialObservation {
        val ut = time.toUniversalTime()
        val distance = moon.getDistance(ut)
        val horizonCoordinate = AstroUtils.getLocation(
            moon,
            ut,
            location,
            withRefraction,
            withParallax,
            distance
        )
        val diameter = moon.getAngularDiameter(ut, location, distance)
        return CelestialObservation(
            Bearing.from(horizonCoordinate.azimuth.toFloat()),
            horizonCoordinate.altitude.toFloat(),
            diameter.toFloat(),
            distance = distance
        )
    }

    fun getMoonECEF(time: ZonedDateTime): Vector3Precise {
        return AstroUtils.getECEF(moon, time.toUniversalTime())
    }

    fun getNextMoonset(
        time: ZonedDateTime,
        location: Coordinate
    ): ZonedDateTime? {
        val today = getMoonEvents(time, location)
        if (today.set != null && today.set > time) {
            return today.set
        }

        val tomorrow = getMoonEvents(time.plusDays(1), location)
        if (tomorrow.set != null && tomorrow.set > time) {
            return tomorrow.set
        }

        return null
    }

    fun getNextMoonrise(
        time: ZonedDateTime,
        location: Coordinate
    ): ZonedDateTime? {
        val today = getMoonEvents(time, location)
        if (today.rise != null && today.rise > time) {
            return today.rise
        }

        val tomorrow = getMoonEvents(time.plusDays(1), location)
        if (tomorrow.rise != null && tomorrow.rise > time) {
            return tomorrow.rise
        }

        return null
    }

    fun getMoonPhase(date: ZonedDateTime): MoonPhase {
        return moon.getPhase(date.toUniversalTime())
    }

    fun isMoonUp(
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): Boolean {
        return getMoonPosition(time, location, withRefraction, withParallax).altitude > 0
    }

    /**
     * Determines if the moon is between its rise and set, which are when its upper limb is on the horizon
     */
    fun isAboveRiseSetAltitude(time: ZonedDateTime, location: Coordinate): Boolean {
        return getMoonPosition(time, location).altitude > STANDARD_ALTITUDE
    }

    private fun getMoonDistance(time: ZonedDateTime): Distance {
        return moon.getDistance(time.toUniversalTime())
    }

    fun isSuperMoon(time: ZonedDateTime): Boolean {
        val phase = getMoonPhase(time)
        if (phase.phase != MoonTruePhase.Full) {
            return false
        }
        val distance = getMoonDistance(time)
        return distance.convertTo(DistanceUnits.Kilometers).value <= 360000f
    }

    /**
     * Gets the times the moon is above the horizon within approximately a day.
     * If the sun does not set, it will return from the last rise (or start of day) until the end of the day.
     * @param location The location of the observer
     * @param time The current time
     * @param nextRiseOffset The duration before the next rise to switch to the next day's times
     * @return The range of times the moon is above the horizon or null if it is not above the horizon
     * within approximately a day.
     */
    fun getMoonAboveHorizonTimes(
        location: Coordinate,
        time: ZonedDateTime,
        nextRiseOffset: Duration = Duration.ofHours(6)
    ): Range<ZonedDateTime>? {
        return AboveHorizonFacade.getAboveHorizonTimes(
            location,
            time,
            nextRiseOffset,
            { loc, t -> isAboveRiseSetAltitude(t, loc) },
            { loc, t -> getMoonEvents(t, loc) }
        )
    }

    /**
     * The position angle of the midpoint of the Moon's illuminated limb relative to the
     * observer's local zenith, in degrees. Positive angles are eastward (counterclockwise in an
     * upright, non-mirrored view of the sky).
     */
    fun getZenithAngleOfBrightLimb(time: ZonedDateTime, location: Coordinate): Float {
        return moon.getZenithAngleOfBrightLimb(time.toUniversalTime(), location)
    }

    /**
     * The position angle of the midpoint of the Moon's illuminated limb relative to the
     * moon's North Pole, in degrees. Positive angles are eastward (counterclockwise in an
     * upright, non-mirrored view of the sky).
     */
    fun getPositionAngleOfBrightLimb(time: ZonedDateTime): Float {
        return moon.getPositionAngleOfBrightLimb(time.toUniversalTime()).toFloat()
    }

    /**
     * The parallactic angle of the moon in degrees.
     */
    fun getMoonParallacticAngle(time: ZonedDateTime, location: Coordinate): Float {
        return AstroUtils.getParallacticAngle(moon, time.toUniversalTime(), location)
    }
}

package com.kylecorry.sol.science.astronomy.eclipse.solar

import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import com.kylecorry.sol.science.astronomy.eclipse.Eclipse
import com.kylecorry.sol.science.astronomy.eclipse.EclipseCalculator
import com.kylecorry.sol.science.astronomy.units.ObserverLatitude
import com.kylecorry.sol.units.Coordinate
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * Internal class responsible for calculating solar eclipses.
 *
 * @param precision The precision of the start and end times, default is 1 second.
 * @param maxDuration Maximum duration to search for a solar eclipse, default is 5 years.
 */
internal class SolarEclipseCalculator(
    private val precision: Duration = Duration.ofSeconds(1),
    maxDuration: Duration? = null
) : EclipseCalculator {

    private val provider = SolarEclipseParameterProvider()

    private val _maxDuration = maxDuration ?: Duration.ofDays(365 * 5)
    private val _minEclipseDuration = Duration.ofMinutes(1)

    override fun getNextEclipse(after: Instant, location: Coordinate): Eclipse? {
        val maxSearch = after.plus(_maxDuration)

        // The formula to get the next eclipse does not work well when too close to an eclipse,
        // so start 10 days prior, and filter results to be only be after the given time
        var searchTime = after.minus(eclipseSpacing)
        while (searchTime < maxSearch) {
            val maximum = provider.getNextSolarEclipseParameters(searchTime).maximum
            val eclipse = getVisibleEclipse(maximum, location)
            if (eclipse != null && eclipse.end >= after && eclipse.duration >= _minEclipseDuration) {
                return eclipse.takeIf { it.start <= maxSearch }
            }
            searchTime = maximum.plus(eclipseSpacing)
        }

        return null
    }

    override fun getMagnitude(time: Instant, location: Coordinate): Float {
        return getVisible(time, location) { it.getMagnitude() }
    }

    override fun getObscuration(time: Instant, location: Coordinate): Float {
        return getVisible(time, location) { it.getObscuration() }
    }

    private fun getVisibleEclipse(maximum: Instant, location: Coordinate): Eclipse? {
        val track = SolarEclipseTrack.around(maximum.toUTC())
        return getObserver(track, location).getVisibleEclipse(precision)
    }

    private fun getVisible(time: Instant, location: Coordinate, getValue: (SolarEclipseObserver) -> Double): Float {
        val track = SolarEclipseTrack.at(time.toUTC()) ?: return 0f
        val observer = getObserver(track, location)
        val value = getValue(observer)
        return if (observer.sunAboveHorizon >= 0) value.toFloat() else 0f
    }

    private fun getObserver(track: SolarEclipseTrack, location: Coordinate): SolarEclipseObserver {
        val observer = SolarEclipseObserver(track)
        observer.moveTo(
            ObserverLatitude(location.latitude),
            sinDegrees(location.longitude),
            cosDegrees(location.longitude)
        )
        return observer
    }

    private fun Instant.toUTC(): ZonedDateTime {
        return atZone(ZoneOffset.UTC)
    }

    companion object {
        /** Less than the time between two eclipses, which are at least a lunar month apart */
        private val eclipseSpacing = Duration.ofDays(10)
    }
}

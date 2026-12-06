package com.kylecorry.sol.science.oceanography

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.math.optimization.IExtremaFinder
import com.kylecorry.sol.math.optimization.NoisyExtremaFinder
import com.kylecorry.sol.science.astronomy.Astronomy
import com.kylecorry.sol.science.astronomy.moon.MoonTruePhase
import com.kylecorry.sol.science.geophysics.Geophysics
import com.kylecorry.sol.science.oceanography.waterlevel.HarmonicWaterLevelCalculator
import com.kylecorry.sol.science.oceanography.waterlevel.IWaterLevelCalculator
import com.kylecorry.sol.time.Time
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import com.kylecorry.sol.units.DistanceUnits
import com.kylecorry.sol.units.Pressure
import com.kylecorry.sol.units.PressureUnits
import java.time.Duration
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.floor

object Oceanography {

    const val DENSITY_SALT_WATER = 1023.6f
    const val DENSITY_FRESH_WATER = 997.0474f

    // The lunar node is near 90 degrees in this year, so the nodal factors average out to about their 18.6 year
    // means and one year of tides gives about the same datum as the 19 year National Tidal Datum Epoch
    private val MEAN_LOWER_LOW_WATER_START = ZonedDateTime.of(2019, 9, 1, 0, 0, 0, 0, ZoneOffset.UTC)
    private val MEAN_LOWER_LOW_WATER_END = ZonedDateTime.of(2020, 9, 1, 0, 0, 0, 0, ZoneOffset.UTC)
    private const val LUNAR_DAY_HOURS = 24.8412

    fun getDepth(
        pressure: Pressure,
        seaLevelPressure: Pressure,
        isSaltWater: Boolean = true
    ): Distance {
        if (pressure <= seaLevelPressure) {
            return Distance.from(0f, DistanceUnits.Meters)
        }

        val waterDensity = if (isSaltWater) DENSITY_SALT_WATER else DENSITY_FRESH_WATER
        val pressureDiff =
            pressure.convertTo(PressureUnits.Hpa).value - seaLevelPressure.convertTo(
                PressureUnits.Hpa
            ).value

        return Distance.from(
            pressureDiff * 100 / (Geophysics.GRAVITY * waterDensity),
            DistanceUnits.Meters
        )
    }

    fun getTidalRange(time: ZonedDateTime): TidalRange {
        for (i in 0..3) {
            val phase = Astronomy.getMoonPhase(time.minusDays(i.toLong()))

            when (phase.phase) {
                MoonTruePhase.New, MoonTruePhase.Full -> {
                    return TidalRange.Spring
                }

                MoonTruePhase.FirstQuarter, MoonTruePhase.ThirdQuarter -> {
                    return TidalRange.Neap
                }

                else -> {
                    // Do nothing
                }
            }
        }

        return TidalRange.Normal
    }

    /**
     * Gets the tides for the day
     */
    fun getTides(
        waterLevelCalculator: IWaterLevelCalculator,
        start: ZonedDateTime,
        end: ZonedDateTime,
        extremaFinder: IExtremaFinder = NoisyExtremaFinder(1.0, 10)
    ): List<Tide> {
        val range = Duration.between(start, end).toMinutes()
        val extrema = extremaFinder.find(Range(0.0, range.toDouble())) {
            waterLevelCalculator.calculate(start.plusMinutes(it.toLong())).toDouble()
        }
        return extrema.map { Tide(start.plusMinutes(it.point.x.toLong()), it.isHigh, it.point.y) }
    }

    /**
     * Gets the mean lower low water (MLLW), the average height of the lowest tide of each lunar day. This is the
     * datum that NOAA tide predictions use.
     * @param harmonics The tidal harmonics of the location
     * @return The mean lower low water, relative to the mean sea level of the harmonics (usually negative)
     */
    fun getMeanLowerLowWater(harmonics: List<TidalHarmonic>): Float {
        val hours = Duration.between(MEAN_LOWER_LOW_WATER_START, MEAN_LOWER_LOW_WATER_END).toHours().toInt()
        val levels = HarmonicWaterLevelCalculator(harmonics)
            .calculate(MEAN_LOWER_LOW_WATER_START, Duration.ofHours(1), hours)

        val lowerLows = mutableMapOf<Int, Double>()
        for (i in 1 until levels.lastIndex) {
            if (levels[i] < levels[i - 1] && levels[i] <= levels[i + 1]) {
                val lunarDay = floor(i / LUNAR_DAY_HOURS).toInt()
                val low = getParabolaMinimum(
                    levels[i - 1].toDouble(),
                    levels[i].toDouble(),
                    levels[i + 1].toDouble()
                )
                lowerLows[lunarDay] = minOf(lowerLows[lunarDay] ?: low, low)
            }
        }
        return lowerLows.values.average().toFloat()
    }

    /**
     * The minimum of the parabola through three evenly spaced values, which refines a minimum of a sampled series
     */
    private fun getParabolaMinimum(before: Double, at: Double, after: Double): Double {
        val curvature = before - 2 * at + after
        if (curvature <= 0) {
            return at
        }
        return at - (before - after) * (before - after) / (8 * curvature)
    }

    /**
     * Gets the approximate lunitidal interval for the given high tide time.
     * If the location is provided, this will be the local lunitidal interval.
     * @param highTideTime The time of the high tide
     *   (you can pass in a low tide to calculate the low lunitidal interval)
     * @param location The location of the tide.
     *   If not provided, the interval will be calculated for the prime meridian.
     * @return The lunitidal interval or null if it could not be calculated
     */
    fun getLunitidalInterval(
        highTideTime: ZonedDateTime,
        location: Coordinate = Coordinate.zero
    ): Duration? {
        // Step 1: Get the time of the moon transit prior to the high tide
        val over = getLastMoonTransit(location, highTideTime)
        val under = getLastMoonUnderfootTime(location, highTideTime)
        val lastTransit = Time.getClosestPastTime(highTideTime, listOf(over, under)) ?: return null

        // Step 2: Calculate the time between the moon transit and the high tide
        var duration = Duration.between(lastTransit, highTideTime)

        while (duration > Duration.ofHours(12)) {
            duration -= Duration.ofHours(12)
        }

        return duration
    }

    /**
     * Gets the approximate mean lunitidal interval for the given high tide times.
     * If the location is provided, this will be the local lunitidal interval.
     * @param highTideTimes The times of the high tides
     *   (you can pass in low tides to calculate the low lunitidal interval)
     * @param location The location of the tide.
     *   If not provided, the interval will be calculated for the prime meridian.
     * @return The mean lunitidal interval or null if it could not be calculated
     */
    fun getMeanLunitidalInterval(
        highTideTimes: List<ZonedDateTime>,
        location: Coordinate = Coordinate.zero
    ): Duration? {
        val intervals = highTideTimes.mapNotNull { getLunitidalInterval(it, location) }
        if (intervals.isEmpty()) {
            return null
        }

        var averageDuration = Duration.ZERO
        val needsCorrection =
            intervals.any { it > Duration.ofHours(8) } &&
                intervals.any { it < Duration.ofHours(4) }

        for (i in intervals.indices) {
            var interval = intervals[i]
            if (needsCorrection) {
                if (interval < Duration.ofHours(4)) {
                    interval += Duration.ofHours(12)
                }
            }
            averageDuration = averageDuration.plus(interval)
        }

        averageDuration = averageDuration.dividedBy(intervals.size.toLong())

        while (averageDuration > Duration.ofHours(12)) {
            averageDuration -= Duration.ofHours(12)
        }

        return averageDuration
    }

    private fun getLastMoonTransit(location: Coordinate, time: ZonedDateTime): ZonedDateTime? {
        val todayMoon = Astronomy.getMoonEvents(time, location).transit
        val yesterdayMoon = Astronomy.getMoonEvents(time.minusDays(1), location).transit
        val tomorrowMoon = Astronomy.getMoonEvents(time.plusDays(1), location).transit

        return Time.getClosestPastTime(time, listOf(yesterdayMoon, todayMoon, tomorrowMoon))
    }

    private fun getLastMoonUnderfootTime(location: Coordinate, time: ZonedDateTime): ZonedDateTime? {
        return getLastMoonTransit(location.antipode, time)
    }
}

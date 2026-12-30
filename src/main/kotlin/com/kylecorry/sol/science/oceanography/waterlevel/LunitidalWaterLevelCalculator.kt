package com.kylecorry.sol.science.oceanography.waterlevel

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.science.astronomy.Astronomy
import com.kylecorry.sol.science.oceanography.Tide
import com.kylecorry.sol.time.Time
import com.kylecorry.sol.units.Coordinate
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

class LunitidalWaterLevelCalculator(
    private val lunitidalInterval: Duration,
    private val location: Coordinate = Coordinate.zero,
    private val lowLunitidalInterval: Duration? = null,
    private val waterLevelRange: Range<Float>? = null
) : IWaterLevelCalculator {

    init {
        require(waterLevelRange == null || waterLevelRange.start <= waterLevelRange.end) {
            "waterLevelRange start must be less than or equal to end."
        }
    }

    private val moonTransitCache =
        object : LinkedHashMap<Pair<ZonedDateTime, Coordinate>, ZonedDateTime?>() {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<Pair<ZonedDateTime, Coordinate>, ZonedDateTime?>
            ) = size > CACHE_SIZE
        }
    private val antipodeLocation = location.antipode
    private var cachedCalculator: IWaterLevelCalculator? = null
    private var cachedCalculatorTideStart: Tide? = null
    private var cachedCalculatorTideEnd: Tide? = null

    override fun calculate(time: ZonedDateTime): Float {
        val previous = getClosestTide(time, false)
        val next = getClosestTide(time, true)

        if (previous == null || next == null) {
            return 0f
        }

        check(previous != next)

        val calculator = if (previous.isHigh == next.isHigh) {
            val low = getLowTideEstimate(previous.time, next.time)
            if (low.isBefore(time)) {
                getCalculator(
                    Tide.low(low, waterLevelRange?.start),
                    Tide.high(next.time, waterLevelRange?.end)
                )
            } else {
                getCalculator(
                    Tide.high(previous.time, waterLevelRange?.end),
                    Tide.low(low, waterLevelRange?.start)
                )
            }
        } else {
            getCalculator(previous, next)
        }

        val lowestLevel = waterLevelRange?.start ?: -1f
        val highestLevel = waterLevelRange?.end ?: 1f

        val level = calculator.calculate(time).coerceIn(lowestLevel, highestLevel)
        check(level.isFinite())
        check(level in lowestLevel..highestLevel)
        return level
    }

    private fun getLowTideEstimate(timeHighPrevious: ZonedDateTime, timeHighNext: ZonedDateTime): ZonedDateTime {
        require(timeHighPrevious.isBefore(timeHighNext))
        val durationBetween = Duration.between(timeHighPrevious, timeHighNext)
        return timeHighPrevious.plus(durationBetween.dividedBy(2))
    }

    private fun getCalculator(previous: Tide, next: Tide): IWaterLevelCalculator {
        require(previous.time.isBefore(next.time))
        require(previous.isHigh != next.isHigh)
        synchronized(this) {
            if (cachedCalculator != null && cachedCalculatorTideStart == previous && cachedCalculatorTideEnd == next) {
                return checkNotNull(cachedCalculator)
            }
            val calculator = RuleOfTwelfthsWaterLevelCalculator(previous, next)
            cachedCalculator = calculator
            cachedCalculatorTideStart = previous
            cachedCalculatorTideEnd = next
            return calculator
        }
    }

    private fun getClosestTide(time: ZonedDateTime, isNext: Boolean): Tide? {
        return if (lowLunitidalInterval != null) {
            val previousLow = getClosestLowTide(time, isNext)
            val previousHigh = getClosestHighTide(time, isNext)
            getClosestTime(time, listOf(previousLow, previousHigh), isNext)?.let {
                if (it == previousLow) {
                    Tide.low(it, waterLevelRange?.start)
                } else {
                    Tide.high(it, waterLevelRange?.end)
                }
            }
        } else {
            val previousHigh = getClosestHighTide(time, false)
            val nextHigh = getClosestHighTide(time, true)
            val low = if (previousHigh != null && nextHigh != null) {
                getLowTideEstimate(previousHigh, nextHigh)
            } else {
                null
            }
            getClosestTime(time, listOf(previousHigh, low, nextHigh), isNext)?.let {
                if (it == low) {
                    Tide.low(it, waterLevelRange?.start)
                } else {
                    Tide.high(it, waterLevelRange?.end)
                }
            }
        }
    }

    private fun getClosestHighTide(time: ZonedDateTime, isNext: Boolean): ZonedDateTime? {
        return getClosestTime(time, getTideTimes(time, lunitidalInterval), isNext)
    }

    private fun getClosestLowTide(time: ZonedDateTime, isNext: Boolean): ZonedDateTime? {
        return getClosestTime(time, getTideTimes(time, lowLunitidalInterval ?: lunitidalInterval), isNext)
    }

    private fun getTideTimes(time: ZonedDateTime, interval: Duration): List<ZonedDateTime> {
        // The days around the transit which would cause a tide now, so the result doesn't depend on past calls
        val transitTime = time.minus(interval)
        val antipodeTime = transitTime.withZoneSameInstant(Time.getApproximateTimeZone(antipodeLocation))
        val upper = (-1L..1L).mapNotNull { getMoonTransit(transitTime.plusDays(it), location) }
        val lower = (-1L..1L).mapNotNull { getMoonTransit(antipodeTime.plusDays(it), antipodeLocation) }
        return (upper + lower).map { it.plus(interval) }
    }

    private fun getMoonTransit(time: ZonedDateTime, location: Coordinate): ZonedDateTime? {
        val day = time.toLocalDate().atTime(LocalTime.NOON).atZone(time.zone)
        val key = day to location
        synchronized(moonTransitCache) {
            if (key !in moonTransitCache) {
                moonTransitCache[key] = Astronomy.getMoonEvents(day, location).transit
            }
            return moonTransitCache[key]
        }
    }

    private fun getClosestTime(
        currentTime: ZonedDateTime,
        times: List<ZonedDateTime?>,
        isNext: Boolean
    ): ZonedDateTime? {
        return if (isNext) {
            Time.getClosestFutureTime(currentTime, times)
        } else {
            Time.getClosestPastTime(currentTime, times)
        }
    }

    companion object {
        private const val CACHE_SIZE = 24
    }
}

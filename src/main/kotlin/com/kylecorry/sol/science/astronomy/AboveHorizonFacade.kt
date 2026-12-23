package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.time.Time.atEndOfDay
import com.kylecorry.sol.time.Time.atStartOfDay
import com.kylecorry.sol.time.Time.getClosestFutureTime
import com.kylecorry.sol.units.Coordinate
import java.time.Duration
import java.time.ZonedDateTime

internal object AboveHorizonFacade {
    fun getAboveHorizonTimes(
        location: Coordinate,
        time: ZonedDateTime,
        nextRiseOffset: Duration,
        isUpPredicate: (Coordinate, ZonedDateTime) -> Boolean,
        riseSetTransitTimesProducer: (Coordinate, ZonedDateTime) -> RiseSetTransitTimes
    ): Range<ZonedDateTime>? {
        // If it is up, use the last rise to the next set
        // If it is down and is less than nextRiseOffset from the next rise, use the next rise to the next set
        // If it is down and is greater than nextRiseOffset from the next rise, use the last rise to the last set

        val yesterday = riseSetTransitTimesProducer(location, time.minusDays(1))
        val today = riseSetTransitTimesProducer(location, time)
        val tomorrow = riseSetTransitTimesProducer(location, time.plusDays(1))

        val rises = listOfNotNull(yesterday.rise, today.rise, tomorrow.rise)
        val sets = listOfNotNull(yesterday.set, today.set, tomorrow.set)
        val lastRise = rises.filter { it <= time }.maxOrNull()
        val lastSet = sets.filter { it <= time }.maxOrNull()
        val nextRise = getClosestFutureTime(time, rises)
        val nextSet = getClosestFutureTime(time, sets)

        val isUp = isUp(lastRise, lastSet, nextRise, nextSet) ?: isUpPredicate(location, time)
        if (isUp) {
            return Range(lastRise ?: time.atStartOfDay(), nextSet ?: time.atEndOfDay())
        }

        if (nextRise == null || Duration.between(time, nextRise) > nextRiseOffset) {
            if (lastSet == null) {
                return null
            }

            return Range(lastRise ?: lastSet.atStartOfDay(), lastSet)
        }

        return Range(nextRise, nextSet ?: time.atEndOfDay())
    }

    /**
     * Determines if the body is up from the order of its events, or null if there are no events
     */
    private fun isUp(
        lastRise: ZonedDateTime?,
        lastSet: ZonedDateTime?,
        nextRise: ZonedDateTime?,
        nextSet: ZonedDateTime?
    ): Boolean? {
        return when {
            lastRise != null -> lastSet == null || lastRise > lastSet
            lastSet != null -> false
            nextSet != null -> nextRise == null || nextSet < nextRise
            nextRise != null -> false
            else -> null
        }
    }
}

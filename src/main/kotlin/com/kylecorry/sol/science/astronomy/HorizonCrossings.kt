package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.time.Time.middle
import java.time.Duration
import java.time.Instant

enum class HorizonTransition {
    Rise,
    Set
}

data class HorizonCrossing(val time: Instant, val transition: HorizonTransition)

/**
 * @param crossings the rises and sets in order
 */
class HorizonCrossings(
    start: Instant,
    end: Instant,
    val crossings: List<HorizonCrossing>,
    isUpAtStart: Boolean
) {

    val periodsUp: List<Range<Instant>> = buildList {
        var rise = start.takeIf { isUpAtStart }
        for (crossing in crossings) {
            if (crossing.transition == HorizonTransition.Rise) {
                rise = crossing.time
            } else {
                rise?.let { add(Range(it, crossing.time)) }
                rise = null
            }
        }
        rise?.let { add(Range(it, end)) }
    }

    fun isUp(time: Instant): Boolean {
        return periodsUp.any { time >= it.start && time < it.end }
    }

    fun getNext(time: Instant): HorizonCrossing? {
        return crossings.firstOrNull { it.time > time }
    }

    /**
     * @return the periods within the range that it isn't up
     */
    fun getPeriodsDown(range: Range<Instant>): List<Range<Instant>> {
        return range.getGaps(periodsUp)
    }

    /**
     * @return the period with the closest middle to the time, or null if it is never up
     */
    fun getPeriodNear(time: Instant): Range<Instant>? {
        return periodsUp.minByOrNull { Duration.between(it.middle(), time).abs() }
    }

    companion object {
        /**
         * @param interval the time between the positions that are checked
         * @param minimumAltitude the altitude above which it is up
         */
        fun from(
            track: CelestialTrack,
            start: Instant,
            end: Instant,
            interval: Duration,
            minimumAltitude: Float = 0f
        ): HorizonCrossings {
            val altitudes = generateSequence(start) { it + interval }
                .takeWhile { it <= end }
                .map { it to track.getPosition(it).altitude - minimumAltitude }
                .toList()
            val crossings = altitudes.zipWithNext().mapNotNull { (before, after) ->
                val isRise = before.second <= 0 && after.second > 0
                val isSet = before.second > 0 && after.second <= 0
                if (!isRise && !isSet) {
                    return@mapNotNull null
                }
                val percent = before.second / (before.second - after.second)
                HorizonCrossing(
                    before.first.plusMillis((percent * interval.toMillis()).toLong()),
                    if (isRise) HorizonTransition.Rise else HorizonTransition.Set
                )
            }
            return HorizonCrossings(start, end, crossings, isUpAtStart = altitudes.first().second > 0)
        }

        /**
         * @param isUpAtStart only used when it doesn't rise or set
         */
        fun from(
            times: List<RiseSetTransitTimes>,
            start: Instant,
            end: Instant,
            isUpAtStart: () -> Boolean
        ): HorizonCrossings {
            val crossings = times.flatMap {
                listOfNotNull(
                    it.rise?.let { rise -> HorizonCrossing(rise.toInstant(), HorizonTransition.Rise) },
                    it.set?.let { set -> HorizonCrossing(set.toInstant(), HorizonTransition.Set) }
                )
            }.sortedBy { it.time }
            val isUp = crossings.firstOrNull()?.let { it.transition == HorizonTransition.Set } ?: isUpAtStart()
            return HorizonCrossings(start, end, crossings, isUp)
        }
    }
}

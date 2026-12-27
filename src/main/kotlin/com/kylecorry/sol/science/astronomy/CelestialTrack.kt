package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.math.interpolation.Interpolation
import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.units.Bearing
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

/**
 * The path of an object through the sky, which is interpolated between observations
 * @param start the time of the first observation
 * @param interval the time between observations
 * @param observations the observations in order, which must not be empty
 */
class CelestialTrack(
    private val start: Instant,
    private val interval: Duration,
    private val observations: List<CelestialObservation>
) {

    /**
     * @return the azimuth and altitude at the time, or of the closest end if the time is outside of the track
     */
    fun getPosition(time: Instant): CelestialObservation {
        val index = (Duration.between(start, time).toMillis() / interval.toMillis().toFloat())
            .coerceIn(0f, observations.lastIndex.toFloat())
        val previous = observations[index.toInt()]
        val next = observations[(index.toInt() + 1).coerceAtMost(observations.lastIndex)]
        val percent = index - index.toInt()
        val azimuthChange = Trigonometry.deltaAngle(previous.azimuth.value, next.azimuth.value)
        return CelestialObservation(
            Bearing.from(previous.azimuth.value + percent * azimuthChange),
            Interpolation.lerp(percent, previous.altitude, next.altitude)
        )
    }

    /**
     * @return the positions at every interval of the period, and at the end of it
     */
    fun getPath(period: Range<Instant>): List<CelestialObservation> {
        val path = mutableListOf<CelestialObservation>()
        var time = period.start
        while (time < period.end) {
            path.add(getPosition(time))
            time += interval
        }
        path.add(getPosition(period.end))
        return path
    }

    /**
     * Objects like the sun and moon don't return to the same position each day, so the path of a day has a gap. This
     * closes the gap by gradually adjusting the positions near both ends.
     * @return the path with its ends at the same position
     */
    fun getClosedPath(period: Range<Instant>): List<CelestialObservation> {
        val path = getPath(period)
        val altitudeGap = path.last().altitude - path.first().altitude
        val azimuthGap = Trigonometry.deltaAngle(path.first().azimuth.value, path.last().azimuth.value)
        val adjusted = path.size / 4f
        return path.mapIndexed { index, position ->
            val start = (1 - index / adjusted).coerceAtLeast(0f)
            val end = (1 - (path.lastIndex - index) / adjusted).coerceAtLeast(0f)
            val percent = (start - end) / 2
            CelestialObservation(
                Bearing.from(position.azimuth.value + azimuthGap * percent),
                position.altitude + altitudeGap * percent
            )
        }
    }

    companion object {
        /**
         * @param interval the time between observations
         */
        fun from(
            start: ZonedDateTime,
            end: ZonedDateTime,
            interval: Duration,
            getPosition: (ZonedDateTime) -> CelestialObservation
        ): CelestialTrack {
            val observations = generateSequence(start) { it.plus(interval) }
                .takeWhile { it <= end }
                .map(getPosition)
                .toList()
            return CelestialTrack(start.toInstant(), interval, observations)
        }
    }
}

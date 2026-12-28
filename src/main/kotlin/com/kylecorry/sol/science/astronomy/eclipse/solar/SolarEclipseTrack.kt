package com.kylecorry.sol.science.astronomy.eclipse.solar

import com.kylecorry.sol.math.MathExtensions.toRadians
import com.kylecorry.sol.math.Vector3Precise
import com.kylecorry.sol.science.astronomy.AstroUtils
import com.kylecorry.sol.science.astronomy.locators.Moon
import com.kylecorry.sol.science.astronomy.locators.Sun
import com.kylecorry.sol.science.astronomy.units.toUniversalTime
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.acos

/**
 * The positions of the sun and moon during a solar eclipse, or at one moment of it. This can be shared between the
 * [SolarEclipseObserver]s of many locations.
 */
class SolarEclipseTrack private constructor(private val times: List<ZonedDateTime>) {

    internal val size = times.size
    internal val start: Instant = times.first().toInstant()
    internal val end: Instant = times.last().toInstant()

    /** The angular radius of the sun in radians */
    internal val sunRadius: Double

    /** The ECEF x, y, and z of the sun and then the moon at each time, in meters, or NaN until they are calculated */
    private val positions = DoubleArray(size * VALUES_PER_TIME) { Double.NaN }

    init {
        sunRadius = sun.getAngularDiameter(times[size / 2].toUniversalTime()).toRadians() / 2
    }

    internal fun getStep(time: Instant): Double {
        return Duration.between(start, time).toMillis() / pathStep.toMillis().toDouble()
    }

    internal fun getTime(step: Double): Instant {
        return start.plusMillis((step * pathStep.toMillis()).toLong())
    }

    /**
     * @param step the index of the time, which can be between two times
     * @param out filled with the x, y, and z of the sun and then the moon
     */
    internal fun getPositions(step: Double, out: DoubleArray) {
        val start = step.toInt().coerceIn(0, maxOf(size - 2, 0))
        val end = minOf(start + 1, size - 1)
        val fraction = step - start
        calculatePosition(start)
        calculatePosition(end)
        for (i in 0..<VALUES_PER_TIME) {
            val from = positions[start * VALUES_PER_TIME + i]
            out[i] = from + fraction * (positions[end * VALUES_PER_TIME + i] - from)
        }
    }

    private fun calculatePosition(index: Int) {
        val sunIndex = index * VALUES_PER_TIME
        if (positions[sunIndex].isNaN()) {
            getSunPosition(times[index]).toDoubleArray().copyInto(positions, sunIndex)
            getMoonPosition(times[index]).toDoubleArray().copyInto(positions, sunIndex + COORDINATES)
        }
    }

    private fun calculatePositions(): SolarEclipseTrack {
        repeat(size, ::calculatePosition)
        return this
    }

    private fun isEclipse(index: Int): Boolean {
        calculatePosition(index)
        val sun = index * VALUES_PER_TIME
        val moon = sun + COORDINATES
        return isEclipse(
            Vector3Precise(positions[sun], positions[sun + 1], positions[sun + 2]),
            Vector3Precise(positions[moon], positions[moon + 1], positions[moon + 2])
        )
    }

    companion object {
        private const val COORDINATES = 3
        internal const val VALUES_PER_TIME = 2 * COORDINATES

        private val pathStep = Duration.ofMinutes(5)
        private val searchStep = Duration.ofMinutes(30)
        private val maxSearch = Duration.ofDays(20)

        // A solar eclipse lasts less than 6.5 hours across the whole Earth
        private val maxSemiDuration = Duration.ofMinutes(210)

        /** The angle the Earth rotates between two times of a path, in radians */
        internal val ROTATION_PER_STEP = 2 * PI * pathStep.toMinutes() / Duration.ofDays(1).toMinutes()

        // The moon's parallax is at most 1.03 degrees and the radii of the sun and moon add up to at most 0.56 degrees
        private val maxCenterSeparation = 1.6.toRadians()

        private val sun = Sun()
        private val moon = Moon()

        /**
         * Get the sun and moon at a time.
         * @return the track, or null if there isn't a solar eclipse anywhere on Earth
         */
        fun at(time: ZonedDateTime): SolarEclipseTrack? {
            return SolarEclipseTrack(listOf(time)).takeIf { it.isEclipse(0) }
        }

        /**
         * Get the sun and moon throughout the solar eclipse which happens between two times. The whole eclipse is
         * included, even if only part of it is between the times.
         * @param start the start of the search
         * @param end the end of the search, at most 20 days after the start so there is only one eclipse
         * @return the track, or null if there isn't a solar eclipse anywhere on Earth
         */
        fun between(start: ZonedDateTime, end: ZonedDateTime): SolarEclipseTrack? {
            require(Duration.between(start, end) <= maxSearch) { "The search must be at most 20 days" }
            val eclipseTime = generateSequence(start) { it.plus(searchStep) }
                .takeWhile { it <= end }
                .firstOrNull(::isEclipse) ?: return null
            var first = eclipseTime
            while (isEclipse(first)) {
                first = first.minus(searchStep)
            }
            var last = eclipseTime
            while (isEclipse(last)) {
                last = last.plus(searchStep)
            }
            return SolarEclipseTrack(getTimes(first, last)).calculatePositions()
        }

        /**
         * Get the sun and moon throughout the solar eclipse with the given maximum. The positions are calculated when
         * they are needed, so unlike the other tracks, this can't be shared between threads.
         */
        internal fun around(maximum: ZonedDateTime): SolarEclipseTrack {
            return SolarEclipseTrack(getTimes(maximum.minus(maxSemiDuration), maximum.plus(maxSemiDuration)))
        }

        private fun getTimes(start: ZonedDateTime, end: ZonedDateTime): List<ZonedDateTime> {
            return generateSequence(start) { it.plus(pathStep) }.takeWhile { it <= end }.toList()
        }

        private fun isEclipse(time: ZonedDateTime): Boolean {
            return isEclipse(getSunPosition(time), getMoonPosition(time))
        }

        private fun isEclipse(sunPosition: Vector3Precise, moonPosition: Vector3Precise): Boolean {
            val dot = sunPosition.normalize().dot(moonPosition.normalize())
            return acos(dot.coerceIn(-1.0, 1.0)) <= maxCenterSeparation
        }

        private fun getSunPosition(time: ZonedDateTime): Vector3Precise {
            return AstroUtils.getECEF(sun, time.toUniversalTime())
        }

        private fun getMoonPosition(time: ZonedDateTime): Vector3Precise {
            return AstroUtils.getECEF(moon, time.toUniversalTime())
        }
    }
}

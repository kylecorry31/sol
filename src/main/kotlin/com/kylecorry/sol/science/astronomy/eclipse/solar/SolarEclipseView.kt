package com.kylecorry.sol.science.astronomy.eclipse.solar

import com.kylecorry.sol.science.astronomy.units.ObserverLatitude
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.sqrt

/**
 * What an observer sees at one time of a solar eclipse. [observe] changes the time.
 */
internal class SolarEclipseView(private val track: SolarEclipseTrack) {

    /** The last time of the track */
    val lastStep = track.size - 1.0

    private val positions = DoubleArray(SolarEclipseTrack.VALUES_PER_TIME)

    private var observer = ObserverLatitude(0.0, 1.0)
    private var sinLongitude = 0.0
    private var cosLongitude = 1.0
    private var moonDistance = 1.0

    /** The time as an index of the track, which can be between two times */
    var step = Double.NaN
        private set

    var separationX = 0.0
        private set
    var separationY = 0.0
        private set
    var separationZ = 0.0
        private set

    /** The angle of the sun above the horizon with refraction, in radians. This is only accurate near the horizon. */
    var sunAboveHorizon = 0.0
        private set

    fun moveTo(observer: ObserverLatitude, sinLongitude: Double, cosLongitude: Double) {
        this.observer = observer
        this.sinLongitude = sinLongitude
        this.cosLongitude = cosLongitude
    }

    fun observe(step: Double) {
        if (step != this.step) {
            track.getPositions(step, positions)
            this.step = step
        }
        val x = observer.axisDistance * cosLongitude
        val y = observer.axisDistance * sinLongitude
        val z = observer.height

        val sunX = positions[0] - x
        val sunY = positions[1] - y
        val sunZ = positions[2] - z
        val sunScale = 1 / sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ)

        val moonX = positions[3] - x
        val moonY = positions[4] - y
        val moonZ = positions[5] - z
        moonDistance = sqrt(moonX * moonX + moonY * moonY + moonZ * moonZ)
        val moonScale = 1 / moonDistance

        separationX = moonX * moonScale - sunX * sunScale
        separationY = moonY * moonScale - sunY * sunScale
        separationZ = moonZ * moonScale - sunZ * sunScale

        val up = observer.cosLatitude * (cosLongitude * sunX + sinLongitude * sunY) + observer.sinLatitude * sunZ
        sunAboveHorizon = up * sunScale - ObserverLatitude.SIN_REFRACTED_HORIZON
    }

    /**
     * Observes the last sunset or the next sunrise, whichever has more of the sun covered.
     * @return true if the sun is covered
     */
    fun observeSunriseOrSunset(): Boolean {
        val x = positions[0]
        val y = positions[1]
        val z = positions[2]
        val equatorial = sqrt(x * x + y * y)
        val distance = sqrt(equatorial * equatorial + z * z)
        val cosHorizon = (ObserverLatitude.SIN_REFRACTED_HORIZON * distance - observer.sinLatitude * z) /
                (observer.cosLatitude * equatorial)
        if (cosHorizon >= 1 || cosHorizon <= -1) {
            return false
        }
        val horizonAngle = acos(cosHorizon)
        val angleFromNoon = acos(((cosLongitude * x + sinLongitude * y) / equatorial).coerceIn(-1.0, 1.0))
        val isAfternoon = sinLongitude * x - cosLongitude * y > 0
        val hourAngle = if (isAfternoon) angleFromNoon else 2 * PI - angleFromNoon
        val sunset = step - (hourAngle - horizonAngle) / SolarEclipseTrack.ROTATION_PER_STEP
        val sunrise = step + (2 * PI - horizonAngle - hourAngle) / SolarEclipseTrack.ROTATION_PER_STEP
        val best = if (getObscurationAt(sunset) > getObscurationAt(sunrise)) sunset else sunrise
        return getObscurationAt(best) > 0
    }

    /**
     * Gets the angle between the sun and moon in radians.
     */
    fun getSeparation(): Double {
        val chord = sqrt(separationX * separationX + separationY * separationY + separationZ * separationZ)
        return 2 * asin((chord / 2).coerceAtMost(1.0))
    }

    /**
     * Gets the fraction of the sun which is covered, even if the sun is down.
     */
    fun getObscuration(): Double {
        val sunRadius = track.sunRadius
        val moonRadius = MOON_RADIUS / moonDistance
        val separation = getSeparation()
        if (separation >= sunRadius + moonRadius) {
            return 0.0
        }
        return getCoveredFraction(separation, sunRadius, moonRadius)
    }

    /**
     * Gets the fraction of the sun's diameter which is covered, even if the sun is down.
     */
    fun getMagnitude(): Double {
        val contact = track.sunRadius + MOON_RADIUS / moonDistance
        return ((contact - getSeparation()) / (2 * track.sunRadius)).coerceAtLeast(0.0)
    }

    private fun getObscurationAt(step: Double): Double {
        if (step < 0 || step > lastStep) {
            return 0.0
        }
        observe(step)
        return getObscuration()
    }

    companion object {
        /** The radius of the moon in meters */
        private const val MOON_RADIUS = 1737930.0

        /**
         * @param separation the angle between the centers, which must be less than the radii added together
         */
        private fun getCoveredFraction(separation: Double, sunRadius: Double, moonRadius: Double): Double {
            val ratio = moonRadius / sunRadius
            if (separation <= abs(moonRadius - sunRadius)) {
                return (ratio * ratio).coerceAtMost(1.0)
            }
            val distance = separation / sunRadius
            val sunCosine = (distance * distance + 1 - ratio * ratio) / (2 * distance)
            val moonCosine = (distance * distance + ratio * ratio - 1) / (2 * distance * ratio)
            val halfChord = sqrt((1 - sunCosine * sunCosine).coerceAtLeast(0.0))
            val area = acos(sunCosine.coerceIn(-1.0, 1.0)) +
                    ratio * ratio * acos(moonCosine.coerceIn(-1.0, 1.0)) -
                    distance * halfChord
            return area / PI
        }
    }
}

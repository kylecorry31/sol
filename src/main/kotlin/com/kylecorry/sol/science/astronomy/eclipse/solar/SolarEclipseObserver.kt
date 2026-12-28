package com.kylecorry.sol.science.astronomy.eclipse.solar

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.science.astronomy.AstroSearch
import com.kylecorry.sol.science.astronomy.eclipse.Eclipse
import com.kylecorry.sol.science.astronomy.units.ObserverLatitude
import java.time.Duration
import java.time.Instant
import kotlin.math.abs

/**
 * Calculates how much of the sun is covered during a solar eclipse, without refraction of the separation between the
 * sun and moon. Create one of these to calculate many locations.
 *
 * This is not thread safe, and [moveTo] must be called before anything is calculated.
 */
class SolarEclipseObserver(private val track: SolarEclipseTrack) {

    private val view = SolarEclipseView(track)
    private var peakStep = view.lastStep / 2

    /**
     * The angle of the sun above the horizon with refraction, in radians, at the last calculated time. This is only
     * accurate near the horizon.
     */
    val sunAboveHorizon: Double
        get() = view.sunAboveHorizon

    fun moveTo(observer: ObserverLatitude, sinLongitude: Double, cosLongitude: Double) {
        view.moveTo(observer, sinLongitude, cosLongitude)
    }

    /**
     * Gets the fraction of the sun which is covered at the start of the track, even if the sun is down.
     */
    fun getObscuration(): Double {
        view.observe(0.0)
        return view.getObscuration()
    }

    /**
     * Gets the most of the sun which is covered while it is up. This is faster when the last location was nearby.
     */
    fun getPeakObscuration(): Double {
        return if (observeVisiblePeak()) view.getObscuration() else 0.0
    }

    /**
     * Gets the eclipse which is visible while the sun is up, or null if there isn't one.
     */
    internal fun getVisibleEclipse(precision: Duration): Eclipse? {
        if (!observeVisiblePeak()) {
            return null
        }
        val magnitude = view.getMagnitude()
        val obscuration = view.getObscuration()
        val peak = track.getTime(view.step)
        // The sun can be slightly below the horizon at the peak if it is limited by sunrise or sunset
        val start = AstroSearch.findStart(Range(track.start, peak), precision, ::isVisible) ?: peak
        val end = AstroSearch.findEnd(Range(peak, track.end), precision, ::isVisible) ?: peak
        return Eclipse(start, end, magnitude.toFloat(), obscuration.toFloat(), peak)
    }

    /**
     * Gets the fraction of the sun's diameter which is covered at the start of the track, even if the sun is down.
     */
    internal fun getMagnitude(): Double {
        view.observe(0.0)
        return view.getMagnitude()
    }

    /**
     * Gets the angle between the sun and moon at the closest approach, in radians.
     */
    fun getSmallestSeparation(): Double {
        findClosestApproach()
        view.observe(peakStep)
        return view.getSeparation()
    }

    private fun findClosestApproach() {
        if (track.size == 1) {
            return
        }
        repeat(MAX_ITERATIONS) {
            // The closest approach is where the motion from half a step before to half a step after is sideways
            view.observe(peakStep - 0.5)
            val startX = view.separationX
            val startY = view.separationY
            val startZ = view.separationZ
            view.observe(peakStep + 0.5)
            val dx = view.separationX - startX
            val dy = view.separationY - startY
            val dz = view.separationZ - startZ
            val x = (startX + view.separationX) / 2
            val y = (startY + view.separationY) / 2
            val z = (startZ + view.separationZ) / 2
            val change = (x * dx + y * dy + z * dz) / (dx * dx + dy * dy + dz * dz)
            val previousStep = peakStep
            peakStep = (peakStep - change).coerceIn(0.0, view.lastStep)
            if (abs(peakStep - previousStep) < STEP_TOLERANCE) {
                return
            }
        }
    }

    private fun isVisible(time: Instant): Boolean {
        view.observe(track.getStep(time))
        return sunAboveHorizon >= 0 && view.getMagnitude() > 0
    }

    /**
     * Observes the closest approach, or the sunrise or sunset with the most of the sun covered if it is down then.
     * @return true if the sun is covered
     */
    private fun observeVisiblePeak(): Boolean {
        findClosestApproach()
        view.observe(peakStep)
        if (view.getObscuration() == 0.0) {
            return false
        }
        return sunAboveHorizon >= 0 || view.observeSunriseOrSunset()
    }

    companion object {
        private const val MAX_ITERATIONS = 10
        private const val STEP_TOLERANCE = 0.01
    }
}

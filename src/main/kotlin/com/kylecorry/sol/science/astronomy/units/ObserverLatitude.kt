package com.kylecorry.sol.science.astronomy.units

import com.kylecorry.sol.math.Vector3Precise
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import kotlin.math.sqrt

/**
 * The position of sea level observers at a latitude on the Earth's ellipsoid. This is for calculating what is seen
 * from many locations, since the values for a latitude and longitude can be reused.
 *
 * @param sinLatitude the sine of the geodetic latitude
 * @param cosLatitude the cosine of the geodetic latitude
 */
class ObserverLatitude(val sinLatitude: Double, val cosLatitude: Double) {

    /**
     * @param latitude the geodetic latitude in degrees
     */
    constructor(latitude: Double) : this(sinDegrees(latitude), cosDegrees(latitude))

    /** The distance from the Earth's axis in meters */
    val axisDistance: Double

    /** The distance north of the equator's plane in meters */
    val height: Double

    init {
        val polarSine = POLAR_RADIUS_RATIO * sinLatitude
        val scale = EQUATORIAL_RADIUS / sqrt(cosLatitude * cosLatitude + polarSine * polarSine)
        axisDistance = cosLatitude * scale
        height = POLAR_RADIUS_RATIO * polarSine * scale
    }

    /**
     * Get the sine of the altitude of a body, including parallax but not refraction.
     * @param position the ECEF position of the body in meters
     */
    fun getSinAltitude(position: Vector3Precise, sinLongitude: Double, cosLongitude: Double): Double {
        val x = position.x - axisDistance * cosLongitude
        val y = position.y - axisDistance * sinLongitude
        val z = position.z - height
        val up = cosLatitude * (cosLongitude * x + sinLongitude * y) + sinLatitude * z
        return up / sqrt(x * x + y * y + z * z)
    }

    companion object {
        /**
         * The sine of the altitude of a body, without refraction, when refraction makes it appear on the horizon
         */
        val SIN_REFRACTED_HORIZON = sinDegrees(-0.575)

        internal const val EQUATORIAL_RADIUS = 6378140.0
        private const val POLAR_RADIUS_RATIO = 0.99664719
    }
}

package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.science.astronomy.navigation.HorizonVectors
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.units.Coordinate
import kotlin.math.cos
import kotlin.math.sin

/**
 * Perspective looking toward Earth's center with north up.
 * @param center geographic point beneath the camera
 * @param cameraDistance distance from Earth's center in meters
 * @param focalLength focal length in pixels
 */
class SkyProjection(center: Coordinate, private val cameraDistance: Double, private val focalLength: Double) {
    private val latitude = Math.toRadians(center.latitude)
    private val longitude = Math.toRadians(center.longitude)
    private val sinLat = sin(latitude)
    private val cosLat = cos(latitude)
    private val sinLon = sin(longitude)
    private val cosLon = cos(longitude)

    /** @param observation unrefracted observation at latitude and longitude zero */
    class Body(observation: CelestialObservation) {
        internal val direction = HorizonVectors.toVector(
            observation.azimuth.value.toDouble(), observation.altitude.toDouble()
        )
        internal val distance = observation.distance?.meters()?.value?.toDouble() ?: Double.POSITIVE_INFINITY
    }

    /** Returns offsets from the image center with Y down, or null behind the camera. */
    fun toPixels(body: Body): Vector2? {
        val (east, north, up) = body.direction
        val horizontal = up * cosLon + east * sinLon
        val depth = cameraDistance / body.distance - (horizontal * cosLat + north * sinLat)
        if (depth <= 0) return null
        return Vector2(
            (focalLength * (east * cosLon - up * sinLon) / depth).toFloat(),
            (focalLength * (horizontal * sinLat - north * cosLat) / depth).toFloat()
        )
    }
}

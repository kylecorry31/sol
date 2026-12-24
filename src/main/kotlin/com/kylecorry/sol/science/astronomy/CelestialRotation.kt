package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.MathExtensions.toDegrees
import com.kylecorry.sol.math.Quaternion
import com.kylecorry.sol.math.Vector3
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.units.Bearing
import java.time.Duration
import kotlin.math.asin
import kotlin.math.atan2

/**
 * The apparent rotation of the sky due to the rotation of the Earth. This is faster than recalculating the position of
 * a distant object, but it does not account for the object's own motion or changes in refraction.
 * @param latitude the latitude of the observer
 * @param duration the time to rotate the sky by, which can be negative
 */
internal class CelestialRotation(latitude: Double, duration: Duration) {

    private val east: Vector3
    private val north: Vector3
    private val up: Vector3

    init {
        val days = duration.toMillis() / Duration.ofDays(1).toMillis().toDouble()
        val halfAngle = -(days * SIDEREAL_DEGREES_PER_DAY % 360) / 2
        val sine = sinDegrees(halfAngle)
        val rotation = Quaternion(
            0f,
            (cosDegrees(latitude) * sine).toFloat(),
            (sinDegrees(latitude) * sine).toFloat(),
            cosDegrees(halfAngle).toFloat()
        )
        east = rotation.rotate(Vector3(1f, 0f, 0f))
        north = rotation.rotate(Vector3(0f, 1f, 0f))
        up = rotation.rotate(Vector3(0f, 0f, 1f))
    }

    /**
     * @param direction the unit vector toward the object (East-North-Up)
     */
    fun rotate(direction: Vector3): CelestialObservation {
        val x = direction.x * east.x + direction.y * north.x + direction.z * up.x
        val y = direction.x * east.y + direction.y * north.y + direction.z * up.y
        val z = direction.x * east.z + direction.y * north.z + direction.z * up.z
        return CelestialObservation(
            Bearing.from(atan2(x, y).toDegrees()),
            asin(z.coerceIn(-1f, 1f)).toDegrees()
        )
    }

    companion object {
        private const val SIDEREAL_DEGREES_PER_DAY = 360.98564736629
    }
}

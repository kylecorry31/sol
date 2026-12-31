package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.math.MathExtensions.toDegrees
import com.kylecorry.sol.math.MathExtensions.toRadians
import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.arithmetic.Arithmetic.clamp
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import com.kylecorry.sol.units.Coordinate
import kotlin.math.atan
import kotlin.math.ln
import kotlin.math.sinh

class MercatorProjection(private val scale: Float = 1f) : IMapProjection {
    override fun toCoordinate(pixel: Vector2): Coordinate {
        val longitude = (pixel.x / scale).toDegrees()
        val latitude = (atan(sinh(pixel.y / scale))).toDegrees()
        return Coordinate(
            clamp(latitude.toDouble(), -90.0, 90.0),
            Coordinate.toLongitude(longitude.toDouble())
        )
    }

    override fun toPixels(location: Coordinate): Vector2 {
        return toPixels(location.latitude, location.longitude)
    }

    override fun toPixels(latitude: Double, longitude: Double) = Vector2(projectX(longitude), projectY(latitude))

    override fun prepareGrid(grid: GeographicGrid): PreparedGrid =
        prepareCylindricalGrid(this, grid, ::projectX, ::projectY)

    override fun toPixelsGrid(latitudes: DoubleArray, longitudes: DoubleArray) =
        cylindricalGrid(latitudes, longitudes, ::projectX, ::projectY)

    private fun projectX(longitude: Double) = (scale * longitude.toRadians()).toFloat()

    private fun projectY(latitude: Double): Float {
        val sinLat = sinDegrees(latitude)
        return (scale * 0.5 * ln((1 + sinLat) / (1 - sinLat))).toFloat()
    }

    companion object {
        fun getScaleForLatitude(latitude: Double): Float {
            return cosDegrees(latitude).toFloat()
        }

        const val MAX_LATITUDE = 85.05112878
        const val MIN_LATITUDE = -85.05112878
    }

}

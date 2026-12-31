package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.math.MathExtensions.toDegrees
import com.kylecorry.sol.math.MathExtensions.toRadians
import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.arithmetic.Arithmetic.clamp
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.units.Coordinate

class CylindricalEquidistantProjection(private val scale: Float = 1f) : IMapProjection {

    override fun toCoordinate(pixel: Vector2): Coordinate {
        val longitude = (pixel.x / scale).toDouble().toDegrees()
        val latitude = (pixel.y / scale).toDouble().toDegrees()
        return Coordinate(
            clamp(latitude, -90.0, 90.0),
            Coordinate.toLongitude(longitude)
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

    private fun projectY(latitude: Double) = (scale * latitude.toRadians()).toFloat()

    companion object {
        fun getScaleForLatitude(latitude: Double): Float {
            return cosDegrees(latitude).toFloat()
        }
    }

}

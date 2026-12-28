package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.units.Coordinate

interface IMapProjection {

    fun toPixels(location: Coordinate): Vector2

    fun toPixels(latitude: Double, longitude: Double): Vector2

    /** Returns interleaved X,Y pairs, one row per latitude in the supplied longitude order. */
    fun toPixelsGrid(latitudes: DoubleArray, longitudes: DoubleArray): FloatArray {
        val pixels = FloatArray(2 * latitudes.size * longitudes.size)
        var index = 0
        for (latitude in latitudes) {
            for (longitude in longitudes) {
                val point = toPixels(latitude, longitude)
                pixels[index++] = point.x
                pixels[index++] = point.y
            }
        }
        return pixels
    }

    /** Each returned segment can be drawn without connecting it to the next. */
    fun projectPath(points: List<Coordinate>): List<List<Vector2>> = listOf(points.map { toPixels(it) })

    fun toCoordinate(pixel: Vector2): Coordinate

}

internal inline fun cylindricalGrid(
    latitudes: DoubleArray,
    longitudes: DoubleArray,
    projectX: (Double) -> Float,
    projectY: (Double) -> Float
): FloatArray {
    if (latitudes.isEmpty() || longitudes.isEmpty()) return FloatArray(0)
    val xs = FloatArray(longitudes.size) { projectX(longitudes[it]) }
    val pixels = FloatArray(2 * latitudes.size * xs.size)
    var index = 0
    for (latitude in latitudes) {
        val y = projectY(latitude)
        for (x in xs) {
            pixels[index++] = x
            pixels[index++] = y
        }
    }
    return pixels
}

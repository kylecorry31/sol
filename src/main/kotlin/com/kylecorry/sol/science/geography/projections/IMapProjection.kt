package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.units.Coordinate

interface IMapProjection {

    fun toPixels(location: Coordinate): Vector2

    fun toPixels(latitude: Double, longitude: Double): Vector2

    fun prepareGrid(grid: GeographicGrid): PreparedGrid = PreparedGrid(this, grid)

    /** Returns interleaved X,Y pairs, one row per latitude in the supplied longitude order. */
    fun toPixelsGrid(latitudes: DoubleArray, longitudes: DoubleArray): FloatArray {
        val pixels = FloatArray(2 * latitudes.size * longitudes.size)
        projectPoints(latitudes, longitudes, latitudes.indices, longitudes.indices, pixels)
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
    writeCylindricalGrid(xs, latitudes.indices, xs.indices, pixels) { projectY(latitudes[it]) }
    return pixels
}

internal inline fun writeCylindricalGrid(
    xs: FloatArray,
    rows: IntRange,
    columns: IntRange,
    output: FloatArray,
    yAt: (Int) -> Float
) {
    var index = 0
    for (row in rows) {
        val y = yAt(row)
        for (column in columns) {
            output[index++] = xs[column]
            output[index++] = y
        }
    }
}

internal fun IMapProjection.projectPoints(
    latitudes: DoubleArray,
    longitudes: DoubleArray,
    rows: IntRange,
    columns: IntRange,
    output: FloatArray
) {
    var index = 0
    for (row in rows) {
        for (column in columns) {
            val point = toPixels(latitudes[row], longitudes[column])
            output[index++] = point.x
            output[index++] = point.y
        }
    }
}

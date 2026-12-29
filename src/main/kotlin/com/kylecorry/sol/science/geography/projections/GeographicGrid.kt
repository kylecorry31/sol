package com.kylecorry.sol.science.geography.projections

import kotlin.math.cos
import kotlin.math.sin

/** Latitude rows and longitude columns in degrees, reusable across camera positions. */
class GeographicGrid(latitudes: DoubleArray, longitudes: DoubleArray) {
    internal val latitudes = latitudes.copyOf()
    internal val longitudes = longitudes.copyOf()
    internal val north by lazy { DoubleArray(this.latitudes.size) { sin(Math.toRadians(this.latitudes[it])) } }
    internal val horizontal by lazy { DoubleArray(this.latitudes.size) { cos(Math.toRadians(this.latitudes[it])) } }
}

open class PreparedGrid internal constructor(
    private val projection: IMapProjection,
    internal val grid: GeographicGrid
) {
    /** Inclusive row and column indices. Writes interleaved x,y pairs in row-major order. */
    fun toPixels(rows: IntRange, columns: IntRange, output: FloatArray): FloatArray {
        require(!rows.isEmpty() && rows.first >= 0 && rows.last < grid.latitudes.size)
        require(!columns.isEmpty() && columns.first >= 0 && columns.last < grid.longitudes.size)
        require(output.size >= 2L * (rows.last - rows.first + 1) * (columns.last - columns.first + 1))
        project(rows, columns, output)
        return output
    }

    internal open fun project(rows: IntRange, columns: IntRange, output: FloatArray) {
        projection.projectPoints(grid.latitudes, grid.longitudes, rows, columns, output)
    }
}

internal class CylindricalGrid(
    projection: IMapProjection,
    grid: GeographicGrid,
    projectX: (Double) -> Float,
    projectY: (Double) -> Float
) : PreparedGrid(projection, grid) {
    private val xs = FloatArray(grid.longitudes.size) { projectX(grid.longitudes[it]) }
    private val ys = FloatArray(grid.latitudes.size) { projectY(grid.latitudes[it]) }

    override fun project(rows: IntRange, columns: IntRange, output: FloatArray) {
        writeCylindricalGrid(xs, rows, columns, output) { ys[it] }
    }
}

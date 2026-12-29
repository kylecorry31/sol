package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.Vector3Precise
import com.kylecorry.sol.units.Coordinate
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pixel Y increases downward. Hidden points project beyond the rim, and inverse
 * projection clamps pixels outside the disk to the horizon.
 * @param radius projected sphere radius in pixels
 */
class OrthographicProjection(
    val center: Coordinate,
    val centerPixel: Vector2,
    val radius: Double
) : IMapProjection {
    private val cx = centerPixel.x
    private val cy = centerPixel.y
    private val lat = Math.toRadians(center.latitude)
    private val s = sin(lat)
    private val c = cos(lat)

    override fun toPixels(location: Coordinate) = toPixels(location.latitude, location.longitude)

    override fun toPixels(latitude: Double, longitude: Double): Vector2 {
        val phi = Math.toRadians(latitude)
        val lambda = Math.toRadians(longitude - center.longitude)
        return project(sin(phi), cos(phi), sin(lambda), cos(lambda), ::Vector2)
    }

    override fun toPixelsGrid(latitudes: DoubleArray, longitudes: DoubleArray): FloatArray {
        val vertices = FloatArray(2 * latitudes.size * longitudes.size)
        if (vertices.isEmpty()) return vertices
        val columns = LongitudeColumns(longitudes)
        val indices = longitudes.indices
        var index = 0
        for (latitude in latitudes) {
            val phi = Math.toRadians(latitude)
            index = columns.writeRow(sin(phi), cos(phi), indices, vertices, index)
        }
        return vertices
    }

    override fun prepareGrid(grid: GeographicGrid) = OrthographicGrid(grid)

    inner class OrthographicGrid internal constructor(grid: GeographicGrid) :
        PreparedGrid(this@OrthographicProjection, grid) {
        private val north = grid.north
        private val horizontal = grid.horizontal
        private val longitudeColumns = LongitudeColumns(grid.longitudes)

        /** Rectangle bounded by the two latitude rows and west-to-east columns in [-180, 180]. */
        fun intersectsHemisphere(top: Int, bottom: Int, left: Int, right: Int): Boolean {
            val west = grid.longitudes[left]
            val east = grid.longitudes[right]
            require(west <= east)
            val nearest = if (center.longitude in west..east) 1.0 else longitudeColumns.nearest(left, right)
            val b = c * nearest
            return s * north[top] + b * horizontal[top] >= -1e-12 ||
                s * north[bottom] + b * horizontal[bottom] >= -1e-12
        }

        internal override fun project(rows: IntRange, columns: IntRange, output: FloatArray) {
            var index = 0
            for (row in rows) {
                index = longitudeColumns.writeRow(north[row], horizontal[row], columns, output, index)
            }
        }
    }

    private inner class LongitudeColumns(longitudes: DoubleArray) {
        private val east = DoubleArray(longitudes.size)
        private val forward = DoubleArray(longitudes.size)

        init {
            for (i in longitudes.indices) {
                val angle = Math.toRadians(longitudes[i] - center.longitude)
                east[i] = sin(angle)
                forward[i] = cos(angle)
            }
        }

        fun nearest(left: Int, right: Int) = max(forward[left], forward[right])

        fun writeRow(sinLat: Double, cosLat: Double, columns: IntRange, output: FloatArray, offset: Int): Int {
            var index = offset
            for (col in columns) {
                project(sinLat, cosLat, east[col], forward[col]) { x, y ->
                    output[index++] = x
                    output[index++] = y
                }
            }
            return index
        }
    }

    private inline fun <T> project(
        sinLat: Double, cosLat: Double, sinLon: Double, cosLon: Double, pixel: (Float, Float) -> T
    ): T {
        val x = cosLat * sinLon
        val z = cosLat * cosLon
        val y = c * sinLat - s * z
        val depth = s * sinLat + c * z
        if (depth < -0.9999999999) return pixel(cx + 2 * radius.toFloat(), cy)
        val scale = if (depth >= 0) radius else radius * (1 - depth) / sqrt(x * x + y * y)
        return pixel((cx + scale * x).toFloat(), (cy - scale * y).toFloat())
    }

    override fun toCoordinate(pixel: Vector2): Coordinate {
        val r = max(radius, hypot(pixel.x - cx, pixel.y - cy).toDouble())
        val x = (pixel.x - cx) / r
        val y = (cy - pixel.y) / r
        val z = sqrt(max(0.0, 1 - x*x - y*y))
        return Coordinate(
            Math.toDegrees(asin((y*c + z*s).coerceIn(-1.0, 1.0))),
            Coordinate.toLongitude(center.longitude + Math.toDegrees(atan2(x, z*c - y*s)))
        )
    }

    /** Returns null if the pixel is outside of the disk. */
    fun getForeshortening(pixel: Vector2): Foreshortening? {
        val x = (pixel.x - cx) / radius
        val y = (pixel.y - cy) / radius
        val depthSquared = 1 - x * x - y * y
        if (depthSquared < 0) return null
        return Foreshortening(Math.toDegrees(atan2(y, x)).toFloat(), sqrt(depthSquared).toFloat())
    }

    internal fun point(location: Coordinate): Vector3Precise {
        val phi = Math.toRadians(location.latitude)
        val lambda = Math.toRadians(location.longitude - center.longitude)
        val z = cos(phi) * cos(lambda)
        return Vector3Precise(cos(phi) * sin(lambda), c * sin(phi) - s * z, s * sin(phi) + c * z)
    }

    override fun projectPath(points: List<Coordinate>): List<List<Vector2>> {
        if (points.size < 2) return emptyList()
        val paths = mutableListOf<MutableList<Vector2>>()
        var a = point(points.first())
        for (i in 1 until points.size) {
            val b = point(points[i])
            if (a.z >= 0 || b.z >= 0) {
                val start = if (a.z < 0) horizon(a, b) else a
                if (paths.isEmpty() || a.z < 0) {
                    paths.add(mutableListOf(pixel(start)))
                }
                val end = if (b.z < 0) horizon(a, b) else b
                appendArc(paths.last(), start, end)
            }
            a = b
        }
        return paths
    }

    private fun pixel(p: Vector3Precise) = Vector2((cx + radius * p.x).toFloat(), (cy - radius * p.y).toFloat())

    // WHY: Each subdivision halves the arc angle until the projected error is subpixel.
    @Suppress("NoRecursion")
    private fun appendArc(path: MutableList<Vector2>, a: Vector3Precise, b: Vector3Precise) {
        val dot = a.dot(b)
        if ((1 - dot) * radius > 2 && dot > -0.999999999999) {
            val mid = (a + b).normalize()
            appendArc(path, a, mid)
            appendArc(path, mid, b)
        } else {
            path.add(pixel(b))
        }
    }
}

/**
 * How a small shape lying on the globe is squashed when projected.
 * @param angle the pixel direction it is squashed in, in degrees clockwise from the positive X axis
 * @param scale the projected size in that direction relative to its true size, from 0 to 1
 */
data class Foreshortening(val angle: Float, val scale: Float)

private fun horizon(a: Vector3Precise, b: Vector3Precise): Vector3Precise {
    val crossing = a + (b - a) * (a.z / (a.z - b.z))
    return if (hypot(crossing.x, crossing.y) < 1e-12) {
        Vector3Precise(1.0, 0.0, 0.0)
    } else {
        crossing.normalize()
    }
}

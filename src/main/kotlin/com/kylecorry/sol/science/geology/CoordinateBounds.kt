package com.kylecorry.sol.science.geology

import com.kylecorry.sol.math.MathExtensions.toDegrees
import com.kylecorry.sol.math.arithmetic.Arithmetic.isCloseTo
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import kotlin.math.absoluteValue
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sin

data class CoordinateBounds(val north: Double, val east: Double, val south: Double, val west: Double) :
    IGeoArea {

    val northWest = Coordinate(north, west)
    val southWest = Coordinate(south, west)
    val northEast = Coordinate(north, east)
    val southEast = Coordinate(south, east)

    val center: Coordinate
        get() {
            val lat = (north + south) / 2
            val lon = if (west <= east) {
                (west + east) / 2
            } else {
                (west + east + 360) / 2
            }

            return Coordinate(lat, Coordinate.toLongitude(lon))
        }

    fun height(): Distance {
        return Distance.meters(
            max(
                northWest.distanceTo(southWest),
                northEast.distanceTo(southEast)
            )
        )
    }

    fun heightDegrees(): Double {
        return (north - south).absoluteValue
    }

    fun widthDegrees(): Double {
        if (containsAllLongitudes()) {
            return 360.0
        }

        return (if (east >= west) {
            east - west
        } else {
            (180 - west) + (east + 180)
        }).absoluteValue
    }

    fun width(): Distance {
        if (0.0 in south..north) {
            return Distance.meters(widthAtLatitude(0.0))
        }

        return Distance.meters(max(widthAtLatitude(south), widthAtLatitude(north)))
    }

    /**
     * Distance along a parallel, split into segments of at most 90 degrees so that
     * widths of 180 degrees or more aren't measured the short way around.
     */
    private fun widthAtLatitude(latitude: Double): Float {
        val degrees = widthDegrees()
        val segments = ceil(degrees / 90).toInt().coerceAtLeast(1)
        var total = 0f
        for (i in 0..<segments) {
            val from = Coordinate(latitude, west + degrees * i / segments)
            val to = Coordinate(latitude, west + degrees * (i + 1) / segments)
            total += from.distanceTo(to)
        }
        return total
    }

    private fun containsAllLongitudes(): Boolean {
        return isCloseTo(west, world.west, 0.0001) && isCloseTo(east, world.east, 0.0001)
    }

    override fun contains(location: Coordinate): Boolean {
        return containsLatitude(location.latitude) && containsLongitude(location.longitude)
    }

    fun containsLatitude(latitude: Double): Boolean {
        return latitude in south..north
    }

    fun containsLongitude(longitude: Double): Boolean {
        return if (containsAllLongitudes()) {
            true
        } else if (west > east) {
            longitude >= west || longitude <= east
        } else {
            longitude in west..east || (longitude == -180.0 && east == 180.0) ||
                    (longitude == 180.0 && west == -180.0)
        }
    }

    fun contains(other: CoordinateBounds): Boolean {
        val containsLatitudes = other.south >= south && other.north <= north
        // How far east of this west edge the other bounds start
        val offset = (other.west - west).mod(360.0)
        return containsLatitudes &&
                (containsAllLongitudes() || offset + other.widthDegrees() <= widthDegrees() + LONGITUDE_TOLERANCE)
    }

    fun intersects(other: CoordinateBounds): Boolean {
        return south <= other.north && other.south <= north &&
                (containsLongitude(other.west) || other.containsLongitude(west))
    }

    fun grow(percent: Float): CoordinateBounds {
        val latDelta = heightDegrees() * percent
        val lonDelta = widthDegrees() * percent

        val newNorth = (north + latDelta).coerceAtMost(90.0)
        val newSouth = (south - latDelta).coerceAtLeast(-90.0)

        val coversAllLongitudes = containsAllLongitudes() || widthDegrees() + 2 * lonDelta >= 360

        val newWest = if (coversAllLongitudes) {
            world.west
        } else {
            Coordinate.toLongitude(west - lonDelta)
        }

        val newEast = if (coversAllLongitudes) {
            world.east
        } else {
            Coordinate.toLongitude(east + lonDelta)
        }

        return CoordinateBounds(newNorth, newEast, newSouth, newWest)
    }

    companion object {

        private const val LONGITUDE_TOLERANCE = 1e-9
        private const val SMALLEST_EARTH_RADIUS = 6335439.0

        val empty = CoordinateBounds(0.0, 0.0, 0.0, 0.0)
        val world = CoordinateBounds(90.0, 180.0, -90.0, -180.0)

        /**
         * @return bounds which contain the whole geofence, and are up to 1% larger than needed
         */
        fun from(geofence: Geofence): CoordinateBounds {
            val center = geofence.center
            // The smallest radius of curvature gives the largest angle, so the bounds aren't too small anywhere
            val angle = geofence.radius.meters().value / SMALLEST_EARTH_RADIUS
            val north = center.latitude + angle.toDegrees()
            val south = center.latitude - angle.toDegrees()

            // A circle which reaches a pole covers every longitude
            if (north >= world.north || south <= world.south) {
                return CoordinateBounds(
                    north.coerceAtMost(world.north),
                    world.east,
                    south.coerceAtLeast(world.south),
                    world.west
                )
            }

            // The circle is widest at a latitude closer to the pole than its center, not due east and west of it
            val longitudeDelta = asin(sin(angle) / cosDegrees(center.latitude)).toDegrees()
            return CoordinateBounds(
                north,
                Coordinate.toLongitude(center.longitude + longitudeDelta),
                south,
                Coordinate.toLongitude(center.longitude - longitudeDelta)
            )
        }

        fun from(points: List<Coordinate>, checkForFullWorld: Boolean = true): CoordinateBounds {
            val (west, east) = getLongitudeBounds(points) ?: return empty
            val north = getNorthLatitudeBound(points) ?: return empty
            val south = getSouthLatitudeBound(points) ?: return empty

            val minLongitude = points.minByOrNull { it.longitude }?.longitude ?: 0.0
            val maxLongitude = points.maxByOrNull { it.longitude }?.longitude ?: 0.0

            // This is to support the case where the whole map is shown
            if (checkForFullWorld && isCloseTo(minLongitude, -180.0, 0.001) && isCloseTo(
                    maxLongitude,
                    180.0,
                    0.001
                )
            ) {
                return CoordinateBounds(north, maxLongitude, south, minLongitude)
            }

            return CoordinateBounds(north, east, south, west)
        }


        /**
         * The points are on a circle, so the bounds are everything except the widest gap between them.
         */
        private fun getLongitudeBounds(points: List<Coordinate>): Pair<Double, Double>? {
            if (points.isEmpty()) return null
            val longitudes = DoubleArray(points.size) { points[it].longitude }
            longitudes.sort()

            var west = longitudes.first()
            var east = longitudes.last()
            var widestGap = west + 360 - east
            for (i in 1 until longitudes.size) {
                val gap = longitudes[i] - longitudes[i - 1]
                if (gap > widestGap || (gap == widestGap && gap < 180.0)) {
                    widestGap = gap
                    west = longitudes[i]
                    east = longitudes[i - 1]
                }
            }
            return if (west == 180.0 && east == -180.0) east to east else west to east
        }

        private fun getSouthLatitudeBound(locations: List<Coordinate>): Double? {
            return locations.minByOrNull { it.latitude }?.latitude
        }

        private fun getNorthLatitudeBound(locations: List<Coordinate>): Double? {
            return locations.maxByOrNull { it.latitude }?.latitude
        }
    }
}

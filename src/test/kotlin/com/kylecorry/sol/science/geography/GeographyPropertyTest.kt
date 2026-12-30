package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeDouble
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.lynx.verifyForAll
import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.science.geography.formatting.DecimalDegreesCoordinateFormat
import com.kylecorry.sol.science.geography.formatting.DegreesDecimalMinutesCoordinateFormat
import com.kylecorry.sol.science.geography.formatting.DegreesMinutesSecondsCoordinateFormat
import com.kylecorry.sol.science.geography.formatting.MGRSCoordinateFormat
import com.kylecorry.sol.science.geography.formatting.OSGBCoordinateFormat
import com.kylecorry.sol.science.geography.formatting.USNGCoordinateFormat
import com.kylecorry.sol.science.geography.formatting.UTMCoordinateFormat
import com.kylecorry.sol.science.geography.projections.AzimuthalEquidistantProjection
import com.kylecorry.sol.science.geography.projections.CylindricalEquidistantProjection
import com.kylecorry.sol.science.geography.projections.MercatorProjection
import com.kylecorry.sol.science.geography.projections.OrthographicProjection
import com.kylecorry.sol.science.geology.CoordinateBounds
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.math.cos
import kotlin.random.Random

class GeographyPropertyTest {

    // Favors the poles, antimeridian, equator and whole degrees, where rounding and wrapping go wrong
    private fun Random.degrees(limit: Int): Double {
        return when (nextInt(5)) {
            0 -> limit.toDouble() * nextInt(-1, 2)
            1 -> nextInt(-limit, limit + 1).toDouble()
            2 -> (nextInt(-limit, limit) + 0.9999999).coerceIn(-limit.toDouble(), limit.toDouble())
            else -> edgeDouble(-limit.toDouble(), limit.toDouble())
        }
    }

    private fun Random.coordinate(maxLatitude: Int = 90) = Coordinate(degrees(maxLatitude), degrees(180))

    private fun isNear(a: Coordinate, b: Coordinate?, degrees: Double): Boolean {
        return b != null && abs(a.latitude - b.latitude) <= degrees &&
            abs((a.longitude - b.longitude).IEEErem(360.0)) * cos(Math.toRadians(a.latitude)) <= degrees
    }

    @Test
    fun decimalFormatsCanBeParsed() {
        val formats = listOf(
            DecimalDegreesCoordinateFormat() to 1e-6,
            DegreesDecimalMinutesCoordinateFormat() to 1e-5,
            DegreesMinutesSecondsCoordinateFormat() to 3e-5
        )
        checkProperty(300, seed = 1, generate = { coordinate() }) { location ->
            formats.all { (format, tolerance) ->
                isNear(location, format.parse(format.toString(location)), tolerance)
            }
        }
    }

    @Test
    fun gridFormatsCanBeParsed() {
        // Each grid rounds to the nearest meter
        val formats = listOf(UTMCoordinateFormat(), MGRSCoordinateFormat(), USNGCoordinateFormat())
        checkProperty(300, seed = 1, generate = { coordinate() }) { location ->
            formats.all { format ->
                isNear(location, format.parse(format.toString(location)), 5e-5)
            }
        }
    }

    @Test
    fun gridFormatsCanBeParsedOnGridEdges() {
        val format = MGRSCoordinateFormat()
        // Just below the equator, and the eastern edge of zone 31V
        val edges = listOf(-180, -158, -3, 0, 45, 179).flatMap { lon ->
            listOf(-1e-7, -4e-6).map { Coordinate(it, lon.toDouble()) }
        } + listOf(56, 60, 63).flatMap { lat ->
            listOf(-1e-7, -4e-6).map { Coordinate(lat.toDouble(), 3 + it) }
        }
        verifyForAll(edges) { location ->
            isNear(location, format.parse(format.toString(location)), 5e-5)
        }
    }

    @Test
    fun osgbCanBeParsedInGreatBritain() {
        val format = OSGBCoordinateFormat()
        checkProperty(100, seed = 1, generate = {
            Coordinate(edgeDouble(50.5, 58.0), edgeDouble(-5.0, 1.0))
        }) { location ->
            isNear(location, format.parse(format.toString(location)), 2e-4)
        }
    }

    @Test
    fun projectionsCanBeInverted() {
        checkProperty(300, seed = 1, generate = {
            Triple(coordinate(85), coordinate(85), edgeFloat(10f, 1000f))
        }) { (location, center, scale) ->
            val cylindrical = CylindricalEquidistantProjection(scale)
            val mercator = MercatorProjection(scale)
            val orthographic = OrthographicProjection(center, Vector2(100f, 200f), scale.toDouble())
            val isVisible = center.degreesBetween(location) < 80
            isNear(location, cylindrical.toCoordinate(cylindrical.toPixels(location)), 1e-3) &&
                isNear(location, mercator.toCoordinate(mercator.toPixels(location)), 1e-3) &&
                (!isVisible || isNear(location, orthographic.toCoordinate(orthographic.toPixels(location)), 0.1))
        }
    }

    @Test
    fun azimuthalEquidistantProjectionCanBeInverted() {
        checkProperty(200, seed = 1, generate = {
            val center = coordinate(60)
            val location = Coordinate(
                center.latitude + edgeDouble(-1.0, 1.0),
                center.longitude + edgeDouble(-1.0, 1.0)
            )
            Triple(center, location, nextBoolean())
        }) { (center, location, isYFlipped) ->
            val projection = AzimuthalEquidistantProjection(center, Vector2(5f, 10f), 0.01f, isYFlipped)
            isNear(location, projection.toCoordinate(projection.toPixels(location)), 0.02)
        }
    }

    // Clusters points around a random meridian so that the antimeridian is often crossed
    private fun Random.points(): List<Coordinate> {
        val middle = degrees(180)
        val spread = if (nextBoolean()) 30.0 else 180.0
        return List(nextInt(1, 8)) {
            Coordinate(degrees(90), middle + nextDouble(-spread, spread))
        }
    }

    @Test
    fun boundsContainTheirPoints() {
        checkProperty(300, seed = 1, generate = { points() }) { points ->
            val bounds = CoordinateBounds.from(points)
            points.all { bounds.contains(it) } && bounds.contains(bounds.center)
        }
    }

    @Test
    fun grownBoundsStillContainThePoints() {
        checkProperty(300, seed = 1, generate = { points() to edgeFloat(0f, 2f) }) { (points, percent) ->
            val grown = CoordinateBounds.from(points).grow(percent)
            points.all { grown.contains(it) }
        }
    }

    @Test
    fun boundsIntersectionIsSymmetric() {
        checkProperty(300, seed = 1, generate = {
            CoordinateBounds.from(points()) to CoordinateBounds.from(points())
        }) { (a, b) ->
            val shared = listOf(a.northEast, a.southWest, a.center).any { b.contains(it) }
            a.intersects(b) == b.intersects(a) && (!shared || a.intersects(b))
        }
    }
}

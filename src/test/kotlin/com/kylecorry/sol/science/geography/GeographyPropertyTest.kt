package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseDouble
import com.kylecorry.lynx.edgeCaseFloat
import com.kylecorry.lynx.everySample
import com.kylecorry.lynx.everyValue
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
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.math.cos
import kotlin.random.Random

/**
 * Writing coordinates as text and reading them back, and projecting them onto a flat surface and back.
 * Generated: coordinates which favor the poles, antimeridian, equator, and whole degrees.
 */
class GeographyPropertyTest {

    // Favors the poles, antimeridian, equator and whole degrees, where rounding and wrapping go wrong
    private fun Random.degrees(limit: Int): Double {
        return when (nextInt(5)) {
            0 -> limit.toDouble() * nextInt(-1, 2)
            1 -> nextInt(-limit, limit + 1).toDouble()
            2 -> (nextInt(-limit, limit) + 0.9999999).coerceIn(-limit.toDouble(), limit.toDouble())
            else -> edgeCaseDouble(-limit.toDouble(), limit.toDouble())
        }
    }

    private fun Random.coordinate(maxLatitude: Int = 90) = Coordinate(degrees(maxLatitude), degrees(180))

    private fun isNear(a: Coordinate, b: Coordinate?, degrees: Double): Boolean {
        return b != null && abs(a.latitude - b.latitude) <= degrees &&
            abs((a.longitude - b.longitude).IEEErem(360.0)) * cos(Math.toRadians(a.latitude)) <= degrees
    }

    @Test
    fun `decimal degree formats can be parsed`() {
        val formats = listOf(
            DecimalDegreesCoordinateFormat() to 1e-6,
            DegreesDecimalMinutesCoordinateFormat() to 1e-5,
            DegreesMinutesSecondsCoordinateFormat() to 3e-5
        )
        checkThat(everySample(300) { coordinate() }).satisfies { location ->
            formats.all { (format, tolerance) ->
                isNear(location, format.parse(format.toString(location)), tolerance)
            }
        }
    }

    // Each grid rounds to the nearest meter
    @Test
    fun `grid formats can be parsed`() {
        val formats = listOf(UTMCoordinateFormat(), MGRSCoordinateFormat(), USNGCoordinateFormat())
        checkThat(everySample(300) { coordinate() }).satisfies { location ->
            formats.all { format ->
                isNear(location, format.parse(format.toString(location)), 5e-5)
            }
        }
    }

    @Test
    fun `MGRS can be parsed on grid edges`() {
        val format = MGRSCoordinateFormat()
        // Just below the equator, and the eastern edge of zone 31V
        val edges = listOf(-180, -158, -3, 0, 45, 179).flatMap { lon ->
            listOf(-1e-7, -4e-6).map { Coordinate(it, lon.toDouble()) }
        } + listOf(56, 60, 63).flatMap { lat ->
            listOf(-1e-7, -4e-6).map { Coordinate(lat.toDouble(), 3 + it) }
        }
        checkThat(everyValue(edges)).satisfies { location ->
            isNear(location, format.parse(format.toString(location)), 5e-5)
        }
    }

    @Test
    fun `OSGB can be parsed in Great Britain`() {
        val format = OSGBCoordinateFormat()
        checkThat(everySample(100) {
            Coordinate(edgeCaseDouble(50.5, 58.0), edgeCaseDouble(-5.0, 1.0))
        }).satisfies { location ->
            isNear(location, format.parse(format.toString(location)), 2e-4)
        }
    }

    private data class View(val location: Coordinate, val center: Coordinate, val scale: Float)

    private fun Random.view() = View(coordinate(85), coordinate(85), edgeCaseFloat(10f, 1000f))

    private data class Nearby(val center: Coordinate, val location: Coordinate, val isYFlipped: Boolean)

    // A location within a degree of the center of the projection
    private fun Random.nearby(): Nearby {
        val center = coordinate(60)
        val location = Coordinate(center.latitude + edgeCaseDouble(-1.0, 1.0), center.longitude + edgeCaseDouble(-1.0, 1.0))
        return Nearby(center, location, nextBoolean())
    }

    @Test
    fun `the cylindrical equidistant projection can be inverted`() {
        checkThat(everySample(300) { view() }).satisfies { view ->
            val projection = CylindricalEquidistantProjection(view.scale)
            isNear(view.location, projection.toCoordinate(projection.toPixels(view.location)), 1e-3)
        }
    }

    @Test
    fun `the Mercator projection can be inverted`() {
        checkThat(everySample(300) { view() }).satisfies { view ->
            val projection = MercatorProjection(view.scale)
            isNear(view.location, projection.toCoordinate(projection.toPixels(view.location)), 1e-3)
        }
    }

    // Locations more than 80 degrees from the center are too close to the edge of the globe to check
    @Test
    fun `the orthographic projection can be inverted`() {
        checkThat(everySample(300) { view() }).satisfies { view ->
            val projection = OrthographicProjection(view.center, Vector2(100f, 200f), view.scale.toDouble())
            view.center.degreesBetween(view.location) >= 80 ||
                isNear(view.location, projection.toCoordinate(projection.toPixels(view.location)), 0.1)
        }
    }

    @Test
    fun `the azimuthal equidistant projection can be inverted`() {
        checkThat(everySample(200) { nearby() }).satisfies { (center, location, isYFlipped) ->
            val projection = AzimuthalEquidistantProjection(center, Vector2(5f, 10f), 0.01f, isYFlipped)
            isNear(location, projection.toCoordinate(projection.toPixels(location)), 0.02)
        }
    }
}

package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.anyBoolean
import com.kylecorry.lynx.anyDouble
import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.anyWeighted
import com.kylecorry.lynx.assume
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.everyValue
import com.kylecorry.lynx.value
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

/**
 * Writing coordinates as text and reading them back, and projecting them onto a flat surface and back.
 * Generated: coordinates which favor the poles, antimeridian, equator, and whole degrees.
 */
class GeographyPropertyTest {

    // Favors the poles, antimeridian, equator and whole degrees, where rounding and wrapping go wrong
    private fun anyDegrees(limit: Int) = anyWeighted(
        2 to anyDouble(-limit.toDouble(), limit.toDouble()),
        1 to anyOf(-limit.toDouble(), 0.0, limit.toDouble()),
        1 to anyValue { anyInt(-limit, limit).value.toDouble() },
        1 to anyValue {
            (anyInt(-limit, limit - 1).value + 0.9999999).coerceIn(-limit.toDouble(), limit.toDouble())
        }
    )

    // Unlike anyCoordinate, this often picks whole degrees and values just short of them
    private fun anyLocation(maxLatitude: Int = 90) = anyValue {
        Coordinate(anyDegrees(maxLatitude).value, anyDegrees(180).value)
    }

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
        checkThat(anyLocation()).satisfies { location ->
            formats.all { (format, tolerance) ->
                isNear(location, format.parse(format.toString(location)), tolerance)
            }
        }
    }

    // Each grid rounds to the nearest meter
    @Test
    fun `grid formats can be parsed`() {
        val formats = listOf(UTMCoordinateFormat(), MGRSCoordinateFormat(), USNGCoordinateFormat())
        checkThat(anyLocation()).satisfies { location ->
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

    private fun anyLocationInGreatBritain() = anyValue {
        Coordinate(anyDouble(50.5, 58.0).value, anyDouble(-5.0, 1.0).value)
    }

    @Test
    fun `OSGB can be parsed in Great Britain`() {
        val format = OSGBCoordinateFormat()
        checkThat(anyLocationInGreatBritain()).satisfies { location ->
            isNear(location, format.parse(format.toString(location)), 2e-4)
        }
    }

    private data class View(val location: Coordinate, val center: Coordinate, val scale: Float)

    private fun anyView() = anyValue {
        View(anyLocation(85).value, anyLocation(85).value, anyFloat(10f, 1000f).value)
    }

    private data class Nearby(val center: Coordinate, val location: Coordinate, val isYFlipped: Boolean)

    // A location within a degree of the center of the projection
    private fun anyNearby() = anyValue {
        val center = anyLocation(60).value
        val offset = anyDouble(-1.0, 1.0)
        val location = Coordinate(center.latitude + offset.value, center.longitude + offset.value)
        Nearby(center, location, anyBoolean().value)
    }

    @Test
    fun `the cylindrical equidistant projection can be inverted`() {
        checkThat(anyView()).satisfies { view ->
            val projection = CylindricalEquidistantProjection(view.scale)
            isNear(view.location, projection.toCoordinate(projection.toPixels(view.location)), 1e-3)
        }
    }

    @Test
    fun `the Mercator projection can be inverted`() {
        checkThat(anyView()).satisfies { view ->
            val projection = MercatorProjection(view.scale)
            isNear(view.location, projection.toCoordinate(projection.toPixels(view.location)), 1e-3)
        }
    }

    // Locations more than 80 degrees from the center are too close to the edge of the globe to check
    @Test
    fun `the orthographic projection can be inverted`() {
        checkThat(anyView()).satisfies { view ->
            val projection = OrthographicProjection(view.center, Vector2(100f, 200f), view.scale.toDouble())
            assume(view.center.degreesBetween(view.location) < 80)
            isNear(view.location, projection.toCoordinate(projection.toPixels(view.location)), 0.1)
        }
    }

    @Test
    fun `the azimuthal equidistant projection can be inverted`() {
        checkThat(anyNearby()).satisfies { (center, location, isYFlipped) ->
            val projection = AzimuthalEquidistantProjection(center, Vector2(5f, 10f), 0.01f, isYFlipped)
            isNear(location, projection.toCoordinate(projection.toPixels(location)), 0.02)
        }
    }
}

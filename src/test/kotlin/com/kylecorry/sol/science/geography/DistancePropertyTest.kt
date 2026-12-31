package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.anyDouble
import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyPair
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.everyPair
import com.kylecorry.lynx.value
import com.kylecorry.sol.tests.anyCoordinate
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Distances and bearings between coordinates.
 * Generated: equatorial arcs, exact and near antipodes, coordinates anywhere on Earth, and journeys of 100 m to 1,000 km starting below 70 degrees latitude.
 */
class DistancePropertyTest {

    // WGS84 pole-to-pole meridian distance in meters, rounded to the nearest millimeter.
    private val halfMeridian = 20_003_931.459

    /** Equatorial arcs up to 179° so the shortest route stays on the equator, including dateline crossings. */
    private fun anyEquatorialArc() = anyValue {
        val start = Coordinate(0.0, anyDouble(-180.0, 180.0).value)
        start to Coordinate(0.0, start.longitude + anyDouble(-179.0, 179.0).value)
    }

    /** Bias toward tiny offsets and the edges of the convergence region. Avoid poles and tied shortest paths. */
    private fun anyNearAntipodes() = anyValue {
        val start = anyCoordinate(maxLatitude = 89.0).value
        val latitudeOffset = anyDouble(0.000001, 0.6).value * anyOf(1, -1).value
        val longitudeOffset = anyDouble(-0.6, 0.6).value
        start to Coordinate(-start.latitude + latitudeOffset, start.longitude + 180 + longitudeOffset)
    }

    @Test
    fun `spherical distance matches the full haversine result`() {
        checkThat(anyPair(anyCoordinate(), anyCoordinate())).satisfies { a, b ->
            a.distanceTo(b, false) == Geography.haversine(a, b)[0]
        }
    }

    @Test
    fun `spherical bearing matches the full haversine result`() {
        checkThat(anyPair(anyCoordinate(), anyCoordinate())).satisfies { a, b ->
            a.bearingTo(b, false) == Bearing.from(Geography.haversine(a, b)[1])
        }
    }

    @Test
    fun `spherical final bearing is the inverse of the return bearing`() {
        checkThat(anyPair(anyCoordinate(), anyCoordinate())).satisfies { a, b ->
            Geography.haversine(a, b)[2] == Bearing.getBearing(Geography.haversine(b, a)[1] + 180)
        }
    }

    @Test
    fun `equatorial distance equals the WGS84 equatorial arc length`() {
        checkThat(anyEquatorialArc()).satisfies { (a, b) ->
            val degrees = abs((b.longitude - a.longitude).IEEErem(360.0))
            val expected = Math.toRadians(degrees) * 6_378_137.0
            // Allow Float rounding and a millimeter for the iterative solution.
            abs(a.distanceTo(b) - expected) <= Math.ulp(expected.toFloat()) / 2.0 + 0.001
        }
    }

    @Test
    fun `ellipsoidal antipodes are half a meridian apart`() {
        checkThat(anyCoordinate()).satisfies { start ->
            // Float spacing at 20,000 km is two meters.
            abs(start.distanceTo(start.antipode) - halfMeridian) <= 1.0
        }
    }

    @Test
    fun `moving away from the antipode cannot shorten the route by more than the displacement`() {
        checkThat(anyNearAntipodes()).satisfies { (a, b) ->
            val antipode = a.antipode
            val latitude = b.latitude - antipode.latitude
            val longitude = (b.longitude - antipode.longitude).IEEErem(360.0)
            // Both WGS84 scale factors are below 112 km per degree. Allow one meter for Float rounding.
            val maxDisplacement = 112_000 * hypot(latitude, longitude)
            a.distanceTo(b).toDouble() in (halfMeridian - maxDisplacement - 1)..(halfMeridian + 1)
        }
    }

    @Test
    fun `reversing a near antipodal route turns its final bearing by 180 degrees`() {
        checkThat(anyNearAntipodes()).satisfies { (a, b) ->
            val arrival = Geography.vincenty(a, b)[2]
            val reverse = Geography.vincenty(b, a)[1]
            // Allow for rounding when converting the Float bearings to degrees.
            abs((arrival - reverse - 180f).IEEErem(360f)) < 0.0001f
        }
    }

    private data class Journey(val start: Coordinate, val distance: Double, val bearing: Float) {
        val end get() = start.plus(distance, Bearing.from(bearing))
    }

    private fun anyJourney() = anyValue {
        Journey(
            anyCoordinate(maxLatitude = 70.0).value,
            anyDouble(100.0, 1_000_000.0).value,
            anyFloat(0f, 360f).value
        )
    }

    @Test
    fun `travelling a distance then measuring it gives the same distance`() {
        checkThat(anyJourney()).satisfies { journey ->
            val measured = journey.start.distanceTo(journey.end, false)
            abs(measured - journey.distance) <= 1 + journey.distance * 1e-6
        }
    }

    @Test
    fun `travelling on a bearing then measuring it gives the same bearing`() {
        checkThat(anyJourney()).satisfies { journey ->
            val direction = journey.start.bearingTo(journey.end, false).value
            abs((direction - journey.bearing).IEEErem(360f)) < 0.05f
        }
    }

    @Test
    fun `antipodes are halfway around the sphere`() {
        val halfway = Coordinate(0.0, 0.0).distanceTo(Coordinate(0.0, 180.0), false)
        checkThat(everyPair(-90..90, -180..0)).satisfies { latitude, longitude ->
            val start = Coordinate(latitude.toDouble(), longitude.toDouble())
            val antipode = Coordinate(-latitude.toDouble(), longitude + 180.0)
            abs(start.distanceTo(antipode, false) - halfway) < 10
        }
    }

    // The sphere is within 0.6% of the ellipsoid
    @Test
    fun `ellipsoid and sphere distances agree`() {
        checkThat(anyPair(anyCoordinate(), anyCoordinate())).satisfies { a, b ->
            val sphere = a.distanceTo(b, false)
            abs(a.distanceTo(b) - sphere) <= 1 + sphere * 0.006f
        }
    }

    @Test
    fun `distance is the same in both directions`() {
        checkThat(anyPair(anyCoordinate(), anyCoordinate())).satisfies { a, b ->
            abs(a.distanceTo(b) - b.distanceTo(a)) <= 1 + a.distanceTo(b, false) * 1e-6f
        }
    }

    @Test
    fun `a location is no distance from itself`() {
        checkThat(anyCoordinate()).satisfies { it.distanceTo(it) == 0f }
    }
}

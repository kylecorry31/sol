package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.MathExtensions.toDegrees
import com.kylecorry.sol.math.Vector3Precise
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.tanDegrees
import com.kylecorry.sol.science.astronomy.locators.ICelestialLocator
import com.kylecorry.sol.science.astronomy.units.EquatorialCoordinate
import com.kylecorry.sol.science.astronomy.units.HorizonCoordinate
import com.kylecorry.sol.science.astronomy.units.UniversalTime
import com.kylecorry.sol.science.astronomy.units.toSiderealTime
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import kotlin.math.atan2

// Algorithms from Jean Meeus (Astronomical Algorithms 2nd Edition)
internal object AstroUtils {

    fun getAltitude(
        locator: ICelestialLocator,
        ut: UniversalTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): Float {
        return getLocation(
            locator.getCoordinates(ut),
            ut,
            location,
            withRefraction,
            if (withParallax) locator.getDistance(ut) else null
        ).altitude.toFloat()
    }

    fun getAltitude(
        coordinate: EquatorialCoordinate,
        ut: UniversalTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        distanceToBody: Distance? = null
    ): Float {
        return getLocation(coordinate, ut, location, withRefraction, distanceToBody).altitude.toFloat()
    }

    fun getAzimuth(
        locator: ICelestialLocator,
        ut: UniversalTime,
        location: Coordinate,
        withParallax: Boolean = false
    ): Bearing {
        val azimuth = getLocation(
            locator.getCoordinates(ut),
            ut,
            location,
            false,
            if (withParallax) locator.getDistance(ut) else null
        ).azimuth.toFloat()
        return Bearing.from(azimuth)
    }

    @Suppress("LongParameterList")
    fun getLocation(
        locator: ICelestialLocator,
        ut: UniversalTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false,
        distance: Distance? = null
    ): HorizonCoordinate {
        val coords = locator.getCoordinates(ut)
        val parallaxDistance = if (withParallax) {
            distance ?: locator.getDistance(ut)
        } else {
            null
        }
        return getLocation(
            coords,
            ut,
            location,
            withRefraction,
            parallaxDistance
        )
    }

    /**
     * Get the ECEF position of a celestial body in meters.
     */
    fun getECEF(locator: ICelestialLocator, ut: UniversalTime): Vector3Precise {
        val coordinates = locator.getCoordinates(ut)
        val distance = checkNotNull(locator.getDistance(ut)).meters().value.toDouble()
        val hourAngle = coordinates.getHourAngle(ut.toSiderealTime(coordinates.isApparent)) * 15
        val equatorialDistance = distance * cosDegrees(coordinates.declination)
        return Vector3Precise(
            equatorialDistance * cosDegrees(hourAngle),
            -equatorialDistance * sinDegrees(hourAngle),
            distance * sinDegrees(coordinates.declination)
        )
    }

    fun getParallacticAngle(
        locator: ICelestialLocator,
        ut: UniversalTime,
        location: Coordinate
    ): Float {
        val coords = locator.getCoordinates(ut)
        val hourAngle = coords.getHourAngle(ut.toSiderealTime(coords.isApparent).atLongitude(location.longitude)) * 15
        val latitude = location.latitude
        val declination = coords.declination
        val q = atan2(
            sinDegrees(hourAngle),
            (tanDegrees(latitude) * cosDegrees(declination) - sinDegrees(declination) * cosDegrees(
                hourAngle
            ))
        ).toDegrees()
        return q.toFloat()
    }

    private fun getLocation(
        coordinate: EquatorialCoordinate,
        ut: UniversalTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        distanceToBody: Distance? = null
    ): HorizonCoordinate {
        val horizon = if (distanceToBody != null) {
            HorizonCoordinate.fromEquatorial(coordinate, ut, location, distanceToBody)
        } else {
            HorizonCoordinate.fromEquatorial(coordinate, ut, location)
        }
        return if (withRefraction) {
            horizon.withRefraction()
        } else {
            horizon
        }
    }
}

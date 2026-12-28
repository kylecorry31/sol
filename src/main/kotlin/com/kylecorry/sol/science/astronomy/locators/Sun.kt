package com.kylecorry.sol.science.astronomy.locators

import com.kylecorry.sol.math.MathExtensions.toDegrees
import com.kylecorry.sol.math.algebra.Algebra
import com.kylecorry.sol.math.arithmetic.Arithmetic.wrap
import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import com.kylecorry.sol.science.astronomy.corrections.EclipticObliquity
import com.kylecorry.sol.science.astronomy.corrections.LongitudinalNutation
import com.kylecorry.sol.science.astronomy.corrections.TerrestrialTime
import com.kylecorry.sol.science.astronomy.units.EquatorialCoordinate
import com.kylecorry.sol.science.astronomy.units.UniversalTime
import com.kylecorry.sol.science.astronomy.units.toJulianCenturies
import com.kylecorry.sol.time.Time.plusMillis
import com.kylecorry.sol.units.Distance
import kotlin.math.asin
import kotlin.math.atan2

internal class Sun : ICelestialLocator {

    override fun getCoordinates(ut: UniversalTime): EquatorialCoordinate {
        val delta = TerrestrialTime.getDeltaT(ut.year)
        val tt = ut.plusMillis((delta * 1000).toLong())
        val julianCenturiesSinceJ2000 = tt.toJulianCenturies()
        val apparentLongitude = getApparentLongitude(julianCenturiesSinceJ2000)
        val correctedObliquity = getObliquityCorrection(julianCenturiesSinceJ2000)
        val rightAscension = Trigonometry.normalizeAngle(
            atan2(
                cosDegrees(correctedObliquity) * sinDegrees(apparentLongitude),
                cosDegrees(apparentLongitude)
            ).toDegrees()
        )
        val declination = wrap(
            asin(sinDegrees(correctedObliquity) * sinDegrees(apparentLongitude)).toDegrees(),
            -90.0, 90.0
        )
        return EquatorialCoordinate(declination, rightAscension, true)
    }

    override fun getDistance(ut: UniversalTime): Distance {
        val astronomicalUnits = EarthOrbit.getDistance(ut.toJulianCenturies())
        return Distance.kilometers((astronomicalUnits * METERS_PER_ASTRONOMICAL_UNIT / 1000).toFloat())
    }

    fun getAngularDiameter(ut: UniversalTime, distance: Distance? = null): Double {
        val au = (distance ?: getDistance(ut)).meters().value / METERS_PER_ASTRONOMICAL_UNIT
        return 2 * 959.63 / (3600 * au)
    }

    fun getMeanAnomaly(ut: UniversalTime): Double {
        val julianCenturiesSinceJ2000 = ut.toJulianCenturies()
        return getMeanAnomaly(julianCenturiesSinceJ2000)
    }

    private fun getMeanAnomaly(julianCenturiesSinceJ2000: Double): Double {
        return Trigonometry.normalizeAngle(
            Algebra.polynomial(
                julianCenturiesSinceJ2000,
                357.5291092,
                35999.0502909,
                -0.0001536,
                1 / 24490000.0
            )
        )
    }

    private fun getApparentLongitude(julianCenturiesSinceJ2000: Double): Double {
        return Trigonometry.normalizeAngle(
            EarthOrbit.getHeliocentricLongitude(julianCenturiesSinceJ2000) + 180 -
                    ABERRATION + LongitudinalNutation.getNutationInLongitude(julianCenturiesSinceJ2000)
        )
    }

    private fun getObliquityCorrection(julianCenturiesSinceJ2000: Double): Double {
        val e = EclipticObliquity.getMeanObliquityOfEcliptic(julianCenturiesSinceJ2000)
        val omega = Algebra.polynomial(julianCenturiesSinceJ2000, 125.04, -1934.136)
        return e + 0.00256 * cosDegrees(omega)
    }

    companion object {
        private const val METERS_PER_ASTRONOMICAL_UNIT = 149597870700.0

        /** The degrees that the sun appears behind its position because of the Earth's motion */
        private const val ABERRATION = 0.00569
    }

}

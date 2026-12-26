package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import kotlin.math.absoluteValue
import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Zenith sky brightness (nanolamberts) and the naked eye limit under it.
 *
 * Twilight, daylight, and the visual threshold: B. Schaefer, "To the Visual Limits", Sky & Telescope, May 1998.
 * Moonlight: K. Krisciunas and B. Schaefer, "A Model of the Brightness of Moonlight", PASP 103, 1991.
 */
internal object SkyVisibility {
    const val DARK_SKY_LIMITING_MAGNITUDE = 6.5f

    // WHY: Schaefer's V band value at sea level, 40% humidity, 15 C, August, 42 degrees latitude
    private const val EXTINCTION_PER_AIR_MASS = 0.39f
    private const val DARK_SKY_OUTSIDE_ATMOSPHERE_ERGS = 1.0e-13f
    private const val ERGS_TO_NANOLAMBERTS = 1.0e12f / 1.11e-3f
    private const val SUN_V_MAGNITUDE = -26.74f
    private const val V_BAND_ZERO_POINT = -11.05f

    private val zenithAttenuation = transmission(1f)
    private val darkSkyBrightness = DARK_SKY_OUTSIDE_ATMOSPHERE_ERGS * zenithAttenuation * ERGS_TO_NANOLAMBERTS

    fun limit(sunAltitude: Float, moonAltitude: Float, illuminationPercent: Float, lightPollutionRatio: Float): Float {
        val brightness = darkSkyBrightness * (1 + lightPollutionRatio) +
                minOf(twilightBrightness(sunAltitude), daylightBrightness(sunAltitude)) +
                moonBrightness(moonAltitude, illuminationPercent)
        // WHY: Schaefer's absolute limit depends on the observer, so only the loss relative to a dark sky is used
        return DARK_SKY_LIMITING_MAGNITUDE - 2.5f * log10(threshold(brightness) / threshold(darkSkyBrightness))
    }

    fun adjust(limit: Float, altitude: Float): Float {
        return when {
            altitude <= 0f -> Float.NEGATIVE_INFINITY
            altitude >= 90f -> limit
            else -> {
                // WHY: Kasten–Young air mass stays finite near the horizon where the secant approximation breaks down.
                val airMass = 1f / (sinDegrees(altitude) + 0.50572f * (altitude + 6.07995f).pow(-1.6364f))
                limit - EXTINCTION_PER_AIR_MASS * (airMass - 1f).coerceAtLeast(0f)
            }
        }
    }

    private fun twilightBrightness(sunAltitude: Float): Float {
        val zenithDistance = (90f - sunAltitude).coerceAtLeast(1f)
        val ergs = 10f.pow(-0.4f * (SUN_V_MAGNITUDE - V_BAND_ZERO_POINT + 32.5f - sunAltitude)) *
                (100f / zenithDistance) * (1 - zenithAttenuation)
        return ergs * ERGS_TO_NANOLAMBERTS
    }

    private fun daylightBrightness(sunAltitude: Float): Float {
        val zenithDistance = 90f - sunAltitude
        val airMass = if (zenithDistance > 90f) {
            40f
        } else {
            val cosZenith = cosDegrees(zenithDistance)
            1f / (cosZenith + 0.025f * exp(-11f * cosZenith))
        }
        val attenuation = transmission(airMass)
        val scattering = scattering(zenithDistance.coerceAtLeast(1f))
        val ergs = 10f.pow(-0.4f * (SUN_V_MAGNITUDE - V_BAND_ZERO_POINT + 43.27f)) * (1 - zenithAttenuation) *
                (scattering * attenuation + 440000f * (1 - attenuation))
        return ergs * ERGS_TO_NANOLAMBERTS
    }

    private fun moonBrightness(moonAltitude: Float, illuminationPercent: Float): Float {
        if (moonAltitude <= 0f) return 0f
        val phaseAngle = Math.toDegrees(
            acos((2 * illuminationPercent / 100f - 1).coerceIn(-1f, 1f)).toDouble()
        ).toFloat().absoluteValue
        val illuminance = 10f.pow(-0.4f * (3.84f + 0.026f * phaseAngle + 4e-9f * phaseAngle.pow(4)))
        val zenithDistance = 90f - moonAltitude
        val airMass = 1f / sqrt(1 - 0.96f * sinDegrees(zenithDistance).pow(2))
        // WHY: The paper's formula applies at least 10 degrees from the moon,
        // and the limit describes the sky away from it
        return scattering(zenithDistance.coerceAtLeast(10f)) * illuminance * transmission(airMass) *
                (1 - zenithAttenuation)
    }

    private fun scattering(angle: Float): Float {
        val rayleigh = 10f.pow(5.36f) * (1.06f + cosDegrees(angle).pow(2))
        val mie = if (angle < 10f) 6.2e7f / angle.pow(2) else 10f.pow(6.15f - angle / 40f)
        return rayleigh + mie
    }

    private fun transmission(airMass: Float): Float {
        return 10f.pow(-0.4f * EXTINCTION_PER_AIR_MASS * airMass)
    }

    // WHY: The eye switches from rods to cones at about 1500 nanolamberts
    private fun threshold(brightness: Float): Float {
        val isDim = brightness < 1500f
        val c1 = 10f.pow(if (isDim) -9.8f else -8.35f)
        val c2 = 10f.pow(if (isDim) -1.9f else -5.9f)
        return c1 * (1 + sqrt(c2 * brightness)).pow(2)
    }
}

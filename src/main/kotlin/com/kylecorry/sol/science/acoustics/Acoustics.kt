package com.kylecorry.sol.science.acoustics

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

object Acoustics {
    const val SPEED_OF_SOUND_METERS_PER_SECOND = 343f

    /**
     * The ISO 9613-1 absorption of sound by air at sea level
     *
     * @return decibels lost per meter
     */
    fun getAtmosphericAbsorption(hertz: Float, celsius: Float, humidityPercent: Float): Float {
        val kelvin = celsius + 273.15
        val relative = kelvin / 293.15
        val saturation = 10.0.pow(-6.8346 * (273.16 / kelvin).pow(1.261) + 4.6151)
        val water = humidityPercent * saturation
        val oxygen = 24 + 4.04e4 * water * (0.02 + water) / (0.391 + water)
        val nitrogen = relative.pow(-0.5) * (9 + 280 * water * exp(-4.170 * (relative.pow(-1.0 / 3) - 1)))
        val f = hertz.toDouble()
        val absorption = 8.686 * f * f * (
                1.84e-11 * relative.pow(0.5) +
                        relative.pow(-2.5) * (
                        0.01275 * exp(-2239.1 / kelvin) / (oxygen + f * f / oxygen) +
                                0.1068 * exp(-3352.0 / kelvin) / (nitrogen + f * f / nitrogen)
                        )
                )
        return absorption.toFloat()
    }

    /**
     * The ISO 9613-2 loss of sound passing through dense foliage
     *
     * @return decibels lost per meter
     */
    fun getFoliageAbsorption(hertz: Float): Float {
        return when {
            hertz < 2000f -> 0.06f
            hertz < 4000f -> 0.08f
            hertz < 8000f -> 0.09f
            else -> 0.12f
        }
    }

    /**
     * @return the share of the power at this frequency which is left after passing through this much air
     */
    fun getAirTransmission(hertz: Float, meters: Float, celsius: Float, humidityPercent: Float): Float {
        val decibels = getAtmosphericAbsorption(hertz, celsius, humidityPercent) * meters
        return 10f.pow(-decibels / 10f)
    }

    /**
     * @return the frequency in hertz above which sound loses more than half its power on the way to the listener
     */
    fun getHalfPowerFrequency(
        meters: Float,
        celsius: Float,
        humidityPercent: Float,
        throughFoliage: Boolean = false
    ): Float {
        var hertz = 1000f
        while (hertz < 20000f) {
            val foliage = if (throughFoliage) getFoliageAbsorption(hertz) else 0f
            if ((getAtmosphericAbsorption(hertz, celsius, humidityPercent) + foliage) * meters >= 3f) {
                break
            }
            hertz *= 1.05f
        }
        return hertz
    }

    /**
     * @return the amplitude of a sound heard from this far away, as a share of its amplitude at the reference distance
     */
    fun getSphericalSpreading(meters: Float, referenceMeters: Float): Float {
        return referenceMeters / meters
    }

    /**
     * The loudness of a line of sources, such as surf along a beach, each heard at 1 / r^2. The sum along the line is
     * the integral of dx / (d^2 + x^2), which is the change in atan(x / d) / d.
     *
     * @param fromMeters where the stretch of the line starts, measured along it from the point nearest the listener
     * @param offsetMeters the distance from the listener to the line
     * @return the loudness of the stretch, per source per meter, heard as if each source were 1 m away
     */
    fun getLineSourceLoudness(fromMeters: Float, toMeters: Float, offsetMeters: Float): Float {
        return (atan(toMeters / offsetMeters) - atan(fromMeters / offsetMeters)) / offsetMeters
    }

    /**
     * The loudness of sources spread over the ground around the listener, such as raindrops, each heard at 1 / r^2. A
     * ring r away holds 2 pi r dr of the ground, so the rings sum to 2 pi ln(outer / inner).
     *
     * @return the loudness of the ring, per source per square meter, heard as if each source were 1 m away
     */
    fun getRingSourceLoudness(innerMeters: Float, outerMeters: Float): Float {
        return 2f * PI.toFloat() * ln(outerMeters / innerMeters)
    }

    /**
     * A vibrating surface only pushes sound out well once it is wider than about a sixth of a wavelength, and below
     * that it loses power by f^2 for each side it moves air to
     *
     * @return the frequency in hertz above which the surface radiates well
     */
    fun getRadiationCutoffFrequency(radiusMeters: Float): Float {
        return SPEED_OF_SOUND_METERS_PER_SECOND / (2f * PI.toFloat() * radiusMeters)
    }

    /**
     * The power at a frequency of the N shaped pressure pulse which a shock settles into, from its Fourier transform
     * (Few 1969)
     *
     * @param peakHertz the frequency at which the pulse is loudest
     */
    fun getNWavePower(hertz: Float, peakHertz: Float): Float {
        val x = 2.08f * hertz / peakHertz
        val shape = sin(x) / (x * x) - cos(x) / x
        return shape * shape / (peakHertz * peakHertz)
    }

    /**
     * @return the pitch in hertz at which an air bubble of this radius rings in water (Minnaert 1933)
     */
    fun getBubbleResonantFrequency(radiusMillimeters: Float): Float {
        return 3260f / radiusMillimeters
    }

    /**
     * The rate at which a bubble's ring fades, from the viscosity of the water, heat, and the sound it gives off
     * (van den Doel 2005)
     *
     * @return the decay rate of the ring's amplitude, per second
     */
    fun getBubbleDamping(radiusMillimeters: Float): Float {
        val radiusMeters = radiusMillimeters / 1000f
        return 0.13f / radiusMeters + 0.0072f * radiusMeters.pow(-1.5f)
    }
}

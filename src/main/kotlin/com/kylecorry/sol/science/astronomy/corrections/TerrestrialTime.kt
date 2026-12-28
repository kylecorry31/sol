package com.kylecorry.sol.science.astronomy.corrections

import com.kylecorry.sol.math.arithmetic.Arithmetic.square
import com.kylecorry.sol.math.interpolation.Interpolation

internal object TerrestrialTime {

    private const val FIRST_YEAR = 1900
    private const val YEARS_PER_VALUE = 5

    // Observed by the USNO until 2025, then predicted: https://maia.usno.navy.mil/ser7/
    private val deltaT = doubleArrayOf(
        -2.70, 3.92, 10.38, 17.19, 21.41, 23.63, 24.02, 23.91, 24.35, 26.76, 29.15, 31.07, 33.15, 35.74,
        40.18, 45.48, 50.54, 54.34, 56.86, 60.79, 63.83, 64.69, 66.07, 67.64, 69.36, 69.14, 69.97
    )
    private val lastYear = FIRST_YEAR + deltaT.lastIndex * YEARS_PER_VALUE

    /** The change per year predicted by the USNO for the early 2030s */
    private const val FUTURE_RATE = 0.35

    /**
     * The seconds per century squared that the Earth's rotation slows:
     * https://eclipse.gsfc.nasa.gov/SEhelp/deltatpoly2004.html
     */
    private const val LONG_TERM_ACCELERATION = 32.0

    /**
     * Gets the seconds that terrestrial time is ahead of universal time.
     */
    fun getDeltaT(year: Number): Double {
        val y = year.toDouble()
        return when {
            y < FIRST_YEAR -> -20 + LONG_TERM_ACCELERATION * square((y - 1820) / 100)
            y >= lastYear -> deltaT.last() + FUTURE_RATE * (y - lastYear) +
                    LONG_TERM_ACCELERATION * square((y - lastYear) / 100)

            else -> {
                val position = (y - FIRST_YEAR) / YEARS_PER_VALUE
                val index = position.toInt()
                Interpolation.lerp(position - index, deltaT[index], deltaT[index + 1])
            }
        }
    }

}

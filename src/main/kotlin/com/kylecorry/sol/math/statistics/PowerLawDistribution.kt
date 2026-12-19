package com.kylecorry.sol.math.statistics

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

/**
 * Values from the minimum to the maximum, where the chance of a value is proportional to value^exponent
 */
class PowerLawDistribution(val minimum: Float, val maximum: Float, val exponent: Float) {
    // WHY: Integrating x^exponent gives x^(exponent + 1), except at -1 where it gives ln(x)
    private val isLogarithmic = exponent == -1f
    private val raised = exponent + 1f
    private val start = if (isLogarithmic) ln(minimum) else minimum.pow(raised)
    private val span = (if (isLogarithmic) ln(maximum) else maximum.pow(raised)) - start
    private val scale = if (isLogarithmic) 1f / span else raised / span
    private val inverse = 1f / raised

    fun probability(x: Float): Float {
        if (x !in minimum..maximum) {
            return 0f
        }
        return x.pow(exponent) * scale
    }

    fun cumulativeProbability(x: Float): Float {
        val clamped = x.coerceIn(minimum, maximum)
        val integral = if (isLogarithmic) ln(clamped) else clamped.pow(raised)
        return (integral - start) / span
    }

    fun sample(random: Random): Float {
        val integral = start + random.nextFloat() * span
        return if (isLogarithmic) exp(integral) else integral.pow(inverse)
    }
}

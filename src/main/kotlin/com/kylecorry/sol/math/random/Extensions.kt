package com.kylecorry.sol.math.random

import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

fun Random.nextGaussian(): Double {
    var v1: Double
    var v2: Double
    var s: Double
    repeat(128) {
        v1 = nextDouble(-1.0, 1.0)
        v2 = nextDouble(-1.0, 1.0)
        s = v1 * v1 + v2 * v2
        if (s < 1 && s != 0.0) {
            return v1 * sqrt(-2 * ln(s) / s)
        }
    }

    error("Unable to calculate nextGaussian after 128 attempts")
}

fun Random.nextFloat(from: Float, until: Float): Float {
    return from + (until - from) * nextFloat()
}

/**
 * @return a random length, such as the wait until something which happens at random next happens, where shorter
 * lengths are more common, and which is this long on average
 */
fun Random.nextExponential(average: Float = 1f): Float {
    return -ln(1f - nextFloat()) * average
}

/**
 * @return the distance from the center to a random point spread evenly over a ring, where more of the points are
 * further out as the ring is wider there
 */
fun Random.nextRadiusInRing(innerRadius: Float, outerRadius: Float): Float {
    return sqrt(nextFloat(innerRadius * innerRadius, outerRadius * outerRadius))
}

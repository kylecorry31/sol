package com.kylecorry.sol.math.statistics

import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class PowerLawDistributionTest {

    @ParameterizedTest
    @CsvSource("0.25, 2, -1.5", "1, 6.5, -3.3333", "0.04, 2, -3", "1, 10, -1", "1, 4, 2")
    fun isAValidDistribution(minimum: Float, maximum: Float, exponent: Float) {
        val distribution = PowerLawDistribution(minimum, maximum, exponent)
        val steps = 100000
        val step = (maximum - minimum) / steps
        var total = 0f
        repeat(steps) { total += distribution.probability(minimum + (it + 0.5f) * step) * step }

        assertEquals(1f, total, 0.001f)
        assertEquals(0f, distribution.probability(minimum - 0.01f))
        assertEquals(0f, distribution.probability(maximum + 0.01f))
        assertEquals(0f, distribution.cumulativeProbability(minimum), 0.0001f)
        assertEquals(1f, distribution.cumulativeProbability(maximum), 0.0001f)
    }

    @ParameterizedTest
    @CsvSource("0.25, 2, -1.5", "0.04, 2, -3", "1, 10, -1", "1, 4, 2")
    fun samplesFollowTheDistribution(minimum: Float, maximum: Float, exponent: Float) {
        val distribution = PowerLawDistribution(minimum, maximum, exponent)
        val middle = (minimum + maximum) / 2f
        val random = Random(1)
        val samples = List(100000) { distribution.sample(random) }

        assertEquals(true, samples.all { it in minimum..maximum })
        val below = samples.count { it < middle } / samples.size.toFloat()
        assertEquals(distribution.cumulativeProbability(middle), below, 0.01f)
    }
}

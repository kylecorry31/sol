package com.kylecorry.sol.math.random

import com.kylecorry.sol.math.statistics.Statistics
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertTrue

internal class RandomExtensionsTest {

    @Test
    fun nextGaussianHasBoundedAttempts() {
        val random = object : Random() {
            override fun nextBits(bitCount: Int): Int {
                return 0
            }
        }

        assertThrows(IllegalStateException::class.java) {
            random.nextGaussian()
        }
    }

    @Test
    fun nextGaussian() {
        val random = Random(12345)
        val samples = List(100) { random.nextGaussian().toFloat() }
        val mean = Statistics.mean(samples)
        val stdDev = Statistics.stdev(samples, mean = mean)

        assertEquals(0f, mean, 0.1f)
        assertEquals(1f, stdDev, 0.1f)
    }

    @Test
    fun drawsFloatsInARange() {
        val random = Random(1)
        val values = List(10000) { random.nextFloat(-2f, 6f) }

        assertTrue(values.all { it >= -2f && it < 6f })
        assertEquals(2f, values.average().toFloat(), 0.1f)
    }

    @Test
    fun drawsExponentialLengthsWithTheAverage() {
        val random = Random(1)
        val values = List(100000) { random.nextExponential(3f) }

        assertTrue(values.all { it >= 0f })
        assertEquals(3f, values.average().toFloat(), 0.05f)
        // Half of the lengths are shorter than ln(2) of the average
        assertEquals(0.5f, values.count { it < 3f * 0.6931f } / values.size.toFloat(), 0.01f)
    }

    @Test
    fun spreadsPointsEvenlyOverARing() {
        val random = Random(1)
        val values = List(100000) { random.nextRadiusInRing(1f, 3f) }

        assertTrue(values.all { it in 1f..3f })
        // The ring from 1 to 2 holds 3 / 8 of the area of the ring from 1 to 3
        assertEquals(3f / 8f, values.count { it < 2f } / values.size.toFloat(), 0.01f)
    }

}

package com.kylecorry.sol.math.regression

import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class DerivativePredictorTest {

    @ParameterizedTest
    @CsvSource(
        "1, , 1, 3",
        "1, 0.5, 0.5, 4",
        "0.1, , 0.1, 25",
    )
    fun predictNextStartsAfterTheLastSample(sampleStep: Float, step: Float?, expectedStep: Float, n: Int) {
        // Constant velocity of 2
        val samples = (0..5).map { Vector2(it * sampleStep, 2 * it * sampleStep) }

        val actual = DerivativePredictor().predictNext(samples, n, step)

        assertEquals(n, actual.size)
        actual.forEachIndexed { index, point ->
            val expectedX = 5 * sampleStep + (index + 1) * expectedStep
            assertEquals(expectedX, point.x, 0.001f)
            assertEquals(2 * expectedX, point.y, 0.001f)
        }
    }
}

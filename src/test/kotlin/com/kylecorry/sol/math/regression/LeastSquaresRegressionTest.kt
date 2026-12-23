package com.kylecorry.sol.math.regression

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

class LeastSquaresRegressionTest {

    @ParameterizedTest
    @MethodSource("provideRegressions")
    fun fit(inputs: List<List<Float>>, outputs: List<Float>, weights: List<Float>?, expected: List<Float>) {
        val (coefs, regression) = if (weights == null) {
            LeastSquaresRegression(inputs, outputs).let { it.coefs to it }
        } else {
            WeightedLeastSquaresRegression(inputs, outputs, weights).let { it.coefs to it }
        }

        assertEquals(expected.size, coefs.size)
        expected.dropLast(1).zip(coefs).forEach { (expectedSlope, actualSlope) ->
            assertEquals(expectedSlope, actualSlope, 0.0001f)
        }
        assertEquals(expected.last(), coefs.last(), 0.01f)

        val expectedPrediction = expected.last() + inputs.first().zip(expected).sumOf { (x, slope) ->
            x.toDouble() * slope
        }.toFloat()
        assertEquals(expectedPrediction, regression.predict(inputs.first()), 0.01f)
    }

    companion object {
        @JvmStatic
        fun provideRegressions(): Stream<Arguments> {
            val smallX = (0..10).map { listOf(it.toFloat()) }
            val line = (300..310).map { listOf(it.toFloat()) }
            val lineOutput = line.map { 2 * it[0] + 1 }
            val ones = List(line.size) { 1f }

            val pressures = listOf(1005f, 1008f, 1011f, 1014f, 1017f).map { listOf(it) }
            val readings = listOf(12.1f, 12.9f, 14.2f, 14.8f, 16.1f)

            val pressureAndTemperature = listOf(
                listOf(1005f, 280f),
                listOf(1008f, 285f),
                listOf(1011f, 281f),
                listOf(1014f, 290f),
                listOf(1017f, 284f)
            )
            val planeOutput = pressureAndTemperature.map { (x1, x2) -> 0.5f * x1 - 0.25f * x2 + 10 }

            val constantX = List(3) { listOf(5f) }

            return Stream.of(
                Arguments.of(smallX, smallX.map { 2 * it[0] + 1 }, null, listOf(2f, 1f)),
                Arguments.of(line, lineOutput, null, listOf(2f, 1f)),
                Arguments.of(line, lineOutput, ones, listOf(2f, 1f)),
                // Verified with NumPy's lstsq
                Arguments.of(pressures, readings, null, listOf(0.33f, -319.61f)),
                Arguments.of(pressures, readings, listOf(5f, 1f, 1f, 1f, 1f), listOf(0.3252941f, -314.83824f)),
                Arguments.of(pressureAndTemperature, planeOutput, null, listOf(0.5f, -0.25f, 10f)),
                // The slope is unknown
                Arguments.of(constantX, listOf(1f, 2f, 3f), null, listOf(0f, 2f)),
                Arguments.of(constantX, listOf(1f, 2f, 3f), listOf(1f, 1f, 2f), listOf(0f, 2.25f)),
                Arguments.of(constantX, listOf(1f, 2f, 3f), listOf(0f, 0f, 0f), listOf(0f, 0f)),
            )
        }
    }
}

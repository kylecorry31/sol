package com.kylecorry.sol.math.optimization

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.math.Vector2
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream
import kotlin.math.sin

class ExtremaFinderTest {

    @ParameterizedTest
    @MethodSource("provideExtremas")
    fun simpleExtremaFinder(start: Double, end: Double, fn: (x: Double) -> Double, expected: List<Extremum>) {
        val step = 0.01
        val finder = SimpleExtremaFinder(step)
        val actual = finder.find(Range(start, end), fn)
        assertExtremasEqual(expected, actual, step.toFloat(), 0.01f)
    }

    @ParameterizedTest
    @MethodSource("provideExtremas")
    fun goldenSearchExtremaFinder(start: Double, end: Double, fn: (x: Double) -> Double, expected: List<Extremum>) {
        val step = 0.5
        val tolerance = 0.01
        val finder = GoldenSearchExtremaFinder(step, tolerance)
        val actual = finder.find(Range(start, end), fn)
        assertExtremasEqual(expected, actual, tolerance.toFloat() * 2, 0.01f)
    }

    @ParameterizedTest
    @MethodSource("provideExtremas")
    fun iterativeSimpleExtremaFinder(start: Double, end: Double, fn: (x: Double) -> Double, expected: List<Extremum>) {
        val initialStep = 0.5
        val finalStep = 0.01
        val finder = IterativeSimpleExtremaFinder(initialStep, finalStep, 3)
        val actual = finder.find(Range(start, end), fn)
        assertExtremasEqual(expected, actual, finalStep.toFloat() * 2, 0.01f)
    }

    @ParameterizedTest
    @CsvSource(
        // Peak in the middle of the range
        "0.25, -2.0, 2.0",
        // Peak just after the start of the range
        "0.25, 0.0, 2.0",
        // Peak just before the end of the range
        "0.25, -2.0, 0.5",
    )
    fun findsAPeakExactlyBetweenTwoSamples(peak: Double, start: Double, end: Double) {
        val expected = listOf(Extremum(Vector2(peak.toFloat(), 0f), true))
        val fn = { x: Double -> -(x - peak) * (x - peak) }

        val simple = SimpleExtremaFinder(0.5).find(Range(start, end), fn)
        val golden = GoldenSearchExtremaFinder(0.5, 0.001).find(Range(start, end), fn)

        assertExtremasEqual(expected, simple, 0f, 0.1f)
        assertExtremasEqual(expected, golden, 0.01f, 0.01f)
    }

    @Test
    fun findsThePeakOfALongPlateau() {
        val actual = SimpleExtremaFinder(1.0).find(Range(0.0, 1000.0)) { x ->
            minOf(x, 300.0, 900.0 - x)
        }

        assertEquals(listOf(Extremum(Vector2(450f, 300f), true)), actual)
    }

    @Test
    fun aStepIsNotAnExtremum() {
        val actual = SimpleExtremaFinder(1.0).find(Range(0.0, 10.0)) { x ->
            if (x < 3) 0.0 else if (x < 6) 1.0 else 2.0
        }

        assertEquals(emptyList<Extremum>(), actual)
    }

    @Test
    fun aConstantHasNoExtrema() {
        val actual = SimpleExtremaFinder(1.0).find(Range(0.0, 1000.0)) { 1.0 }

        assertEquals(emptyList<Extremum>(), actual)
    }

    @Test
    fun noisyExtremaFinderRejectsSubUnitStepForListInput() {
        assertThrows(IllegalArgumentException::class.java) {
            NoisyExtremaFinder(0.5).find(listOf(1f, 2f, 3f, 4f, 5f))
        }
    }

    @ParameterizedTest
    @CsvSource(
        // Verified with a NumPy implementation of the algorithm
        "0, false, 45;49;60;67",
        "0.15, false, 45;49;58;60",
        "0.5, false, 45;47;49",
        "0, true, 45;49;60;67",
        "0.15, true, 45;49;58;60",
        "0.5, true, 45;47;49",
    )
    fun dispersionExtremaFinder(influence: Float, isInverted: Boolean, expectedIndices: String) {
        // Example data from https://stackoverflow.com/a/22640362
        val values = listOf(
            1f, 1f, 1.1f, 1f, 0.9f, 1f, 1f, 1.1f, 1f, 0.9f, 1f, 1.1f, 1f, 1f, 0.9f, 1f, 1f, 1.1f, 1f, 1f,
            1f, 1f, 1.1f, 0.9f, 1f, 1.1f, 1f, 1f, 0.9f, 1f, 1.1f, 1f, 1f, 1.1f, 1f, 0.8f, 0.9f, 1f, 1.2f, 0.9f,
            1f, 1f, 1.1f, 1.2f, 1f, 1.5f, 1f, 3f, 2f, 5f, 3f, 2f, 1f, 1f, 1f, 0.9f, 1f, 1f, 3f, 2.6f,
            4f, 3f, 3.2f, 2f, 1f, 1f, 0.8f, 4f, 4f, 2f, 2.5f, 1f, 1f, 1f
        ).map { if (isInverted) -it else it }

        val actual = DispersionExtremaFinder(30, 5f, influence).find(values)

        val expected = expectedIndices.split(";").map {
            Extremum(Vector2(it.toFloat(), values[it.toInt()]), !isInverted)
        }
        assertExtremasEqual(expected, actual, 0f, 0f)
    }

    private fun assertExtremasEqual(
        expected: List<Extremum>,
        actual: List<Extremum>,
        xTolerance: Float,
        yTolerance: Float
    ) {
        assert(expected.size == actual.size) { "Expected ${expected.size} extremas but found ${actual.size}" }
        for (i in expected.indices) {
            val expectedExtrema = expected[i]
            val actualExtrema = actual[i]
            assertEquals(actualExtrema.isHigh, expectedExtrema.isHigh)
            assertEquals(actualExtrema.point.x, expectedExtrema.point.x, xTolerance)
            assertEquals(actualExtrema.point.y, expectedExtrema.point.y, yTolerance)
        }
    }

    companion object {
        @JvmStatic
        fun provideExtremas(): Stream<Arguments> {
            return Stream.of(
                // Sin (min and max)
                Arguments.of(
                    0.0,
                    2 * Math.PI,
                    { x: Double -> sin(x) },
                    listOf(
                        Extremum(
                            Vector2(Math.PI.toFloat() / 2f, 1f),
                            true
                        ),
                        Extremum(
                            Vector2(3 * Math.PI.toFloat() / 2f, -1f),
                            false
                        )
                    )
                ),
                // Sin (max only)
                Arguments.of(
                    0.0,
                    Math.PI,
                    { x: Double -> sin(x) },
                    listOf(
                        Extremum(
                            Vector2(Math.PI.toFloat() / 2f, 1f),
                            true
                        )
                    )
                ),
                // Sin (min only)
                Arguments.of(
                    Math.PI,
                    2 * Math.PI,
                    { x: Double -> sin(x) },
                    listOf(
                        Extremum(
                            Vector2(3 * Math.PI.toFloat() / 2f, -1f),
                            false
                        )
                    )
                ),
                // Flat line
                Arguments.of(
                    0.0,
                    10.0,
                    { x: Double -> 1.0 },
                    emptyList<Extremum>()
                ),
                // Linear
                Arguments.of(
                    0.0,
                    10.0,
                    { x: Double -> x },
                    emptyList<Extremum>()
                ),
                // Parabola
                Arguments.of(
                    0.0,
                    10.0,
                    { x: Double -> x * x },
                    listOf(
                        Extremum(
                            Vector2(0f, 0f),
                            false
                        )
                    )
                ),
            )

        }
    }

}

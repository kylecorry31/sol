package com.kylecorry.sol.math.analysis

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import com.kylecorry.sol.math.random.nextFloat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class InPlaceFourierTransformTest {

    @ParameterizedTest
    @ValueSource(ints = [4, 8, 64, 2048])
    fun matchesTheInverseDiscreteFourierTransform(size: Int) {
        val random = Random(size)
        val spectrumReal = FloatArray(size) { random.nextFloat(-1f, 1f) }
        val spectrumImaginary = FloatArray(size) { random.nextFloat(-1f, 1f) }
        val transform = InPlaceFourierTransform.of(size)
        val real = FloatArray(size)
        val imaginary = FloatArray(size)
        for (k in 0 until size) {
            real[transform.bitReversedIndex(k)] = spectrumReal[k]
            imaginary[transform.bitReversedIndex(k)] = spectrumImaginary[k]
        }

        transform.inverse(real, imaginary)

        for (n in 0 until size) {
            var expectedReal = 0.0
            var expectedImaginary = 0.0
            for (k in 0 until size) {
                val angle = 2 * PI * k * n / size
                expectedReal += spectrumReal[k] * cos(angle) - spectrumImaginary[k] * sin(angle)
                expectedImaginary += spectrumReal[k] * sin(angle) + spectrumImaginary[k] * cos(angle)
            }
            assertEquals(expectedReal.toFloat(), real[n], 0.002f * size)
            assertEquals(expectedImaginary.toFloat(), imaginary[n], 0.002f * size)
        }
    }

    @Test
    fun sharesOneTransformPerSize() {
        assertSame(InPlaceFourierTransform.of(64), InPlaceFourierTransform.of(64))
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 2, 6, 100])
    fun rejectsSizesWhichAreNotPowersOfTwo(size: Int) {
        assertThrows(IllegalArgumentException::class.java) { InPlaceFourierTransform.of(size) }
    }
}

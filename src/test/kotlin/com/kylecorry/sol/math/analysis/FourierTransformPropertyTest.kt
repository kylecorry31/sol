package com.kylecorry.sol.math.analysis

import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyList
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.math.ComplexNumber
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The fast Fourier transform and its inverses.
 * Generated: signals with values from -10 to 10, in every power of two length up to 512.
 */
class FourierTransformPropertyTest {

    private fun anySignal(powers: IntRange) = anyValue {
        val size = 1 shl anyInt(powers.first, powers.last).value
        anyList(anyFloat(-10f, 10f), size..size).value
    }

    // One term of the discrete Fourier transform, calculated from its definition
    private fun isTerm(signal: List<Float>, k: Int, actual: ComplexNumber): Boolean {
        val angle = { n: Int -> -2 * PI * k * n / signal.size }
        return abs(actual.real - signal.indices.sumOf { signal[it] * cos(angle(it)) }) < 1e-2 &&
            abs(actual.imaginary - signal.indices.sumOf { signal[it] * sin(angle(it)) }) < 1e-2
    }

    @Test
    fun `the transform matches the definition`() {
        checkThat(anySignal(0..8)).satisfies { signal ->
            val spectrum = FastFourierTransform.fft(signal)
            signal.indices.all { isTerm(signal, it, spectrum[it]) }
        }
    }

    @Test
    fun `the inverse transform returns the signal`() {
        checkThat(anySignal(0..8)).satisfies { signal ->
            val inverted = FastFourierTransform.ifft(FastFourierTransform.fft(signal))
            inverted.zip(signal).all { (a, b) -> abs(a - b) < 1e-3f }
        }
    }

    // The in place transform starts at 4 values, and leaves its output scaled by the size
    @Test
    fun `the in place inverse transform returns the signal`() {
        checkThat(anySignal(2..9)).satisfies { signal ->
            val spectrum = FastFourierTransform.fft(signal)
            val transform = InPlaceFourierTransform.of(signal.size)
            val real = FloatArray(signal.size)
            val imaginary = FloatArray(signal.size)
            for (i in signal.indices) {
                real[transform.bitReversedIndex(i)] = spectrum[i].real
                imaginary[transform.bitReversedIndex(i)] = spectrum[i].imaginary
            }
            transform.inverse(real, imaginary)
            signal.indices.all {
                abs(real[it] / signal.size - signal[it]) < 1e-2f && abs(imaginary[it] / signal.size) < 1e-2f
            }
        }
    }
}

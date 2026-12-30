package com.kylecorry.sol.math.analysis

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.lynx.verifyForAll
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class FourierTransformPropertyTest {

    private fun Random.signal(size: Int) = List(size) { edgeFloat(-10f, 10f) }

    @Test
    fun matchesTheDefinitionAndCanBeInverted() {
        verifyForAll((0..8).map { 1 shl it }) { size ->
            checkProperty(20, seed = 1, generate = { signal(size) }) { data ->
                val spectrum = FastFourierTransform.fft(data)
                val matches = data.indices.all { k ->
                    val angle = { n: Int -> -2 * PI * k * n / size }
                    abs(spectrum[k].real - data.indices.sumOf { data[it] * cos(angle(it)) }) < 1e-2 &&
                        abs(spectrum[k].imaginary - data.indices.sumOf { data[it] * sin(angle(it)) }) < 1e-2
                }
                matches && FastFourierTransform.ifft(spectrum).zip(data).all { (a, b) -> abs(a - b) < 1e-3f }
            }
            true
        }
    }

    @Test
    fun inPlaceInverseMatchesTheAllocatingInverse() {
        verifyForAll((2..9).map { 1 shl it }) { size ->
            checkProperty(20, seed = 1, generate = { signal(size) }) { data ->
                val spectrum = FastFourierTransform.fft(data)
                val transform = InPlaceFourierTransform.of(size)
                val real = FloatArray(size)
                val imaginary = FloatArray(size)
                for (i in 0..<size) {
                    real[transform.bitReversedIndex(i)] = spectrum[i].real
                    imaginary[transform.bitReversedIndex(i)] = spectrum[i].imaginary
                }
                transform.inverse(real, imaginary)
                data.indices.all { abs(real[it] / size - data[it]) < 1e-2f && abs(imaginary[it] / size) < 1e-2f }
            }
            true
        }
    }
}

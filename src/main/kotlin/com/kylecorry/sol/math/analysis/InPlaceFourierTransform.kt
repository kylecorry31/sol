package com.kylecorry.sol.math.analysis

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * A fast Fourier transform which works in place on arrays of floats, so it can run on every block of a stream
 * without allocating. One instance is shared by everything using a size.
 */
class InPlaceFourierTransform private constructor(private val size: Int) {
    private val cosines = FloatArray(size / 2) { cos(2 * PI * it / size).toFloat() }
    private val reverseShift = Integer.numberOfLeadingZeros(size) + 1

    /**
     * @return where the value for this index goes in the input to [inverse]
     */
    fun bitReversedIndex(index: Int): Int {
        return Integer.reverse(index) ushr reverseShift
    }

    /**
     * Replaces a spectrum with the signal it describes, without dividing by the size
     *
     * @param real the real part of each frequency, stored at its [bitReversedIndex]
     * @param imaginary the imaginary part of each frequency, stored at its [bitReversedIndex]
     */
    fun inverse(real: FloatArray, imaginary: FloatArray) {
        val cosines = cosines
        val quarter = size / 4
        for (a in 0 until size step 2) {
            butterfly(real, imaginary, a, a + 1, real[a + 1], imaginary[a + 1])
        }
        // WHY: The second stage has only zero and quarter turns
        for (a in 0 until size - 3 step 4) {
            butterfly(real, imaginary, a, a + 2, real[a + 2], imaginary[a + 2])
            butterfly(real, imaginary, a + 1, a + 3, -imaginary[a + 3], real[a + 3])
        }
        var length = 8
        while (length <= size) {
            val half = length / 2
            val step = size / length
            for (start in 0 until size step length) {
                butterfly(real, imaginary, start, start + half, real[start + half], imaginary[start + half])
                for (i in 1 until half) {
                    val angle = i * step
                    val cos = cosines[angle]
                    // WHY: sin(x) = cos(pi/2 - x), so the two rotations share one half-cycle table
                    val sin = cosines[abs(quarter - angle)]
                    val a = start + i
                    val b = a + half
                    val r = real[b] * cos - imaginary[b] * sin
                    val m = real[b] * sin + imaginary[b] * cos
                    butterfly(real, imaginary, a, b, r, m)
                }
            }
            length *= 2
        }
    }

    @Suppress("LongParameterList")
    private fun butterfly(
        real: FloatArray,
        imaginary: FloatArray,
        a: Int,
        b: Int,
        rotatedReal: Float,
        rotatedImaginary: Float
    ) {
        real[b] = real[a] - rotatedReal
        imaginary[b] = imaginary[a] - rotatedImaginary
        real[a] += rotatedReal
        imaginary[a] += rotatedImaginary
    }

    companion object {
        private val bySize = HashMap<Int, InPlaceFourierTransform>()

        /**
         * @param size a power of 2, at least 4
         */
        fun of(size: Int): InPlaceFourierTransform {
            require(size >= 4 && size and (size - 1) == 0) { "The size must be a power of 2, at least 4" }
            return synchronized(bySize) { bySize.getOrPut(size) { InPlaceFourierTransform(size) } }
        }
    }
}

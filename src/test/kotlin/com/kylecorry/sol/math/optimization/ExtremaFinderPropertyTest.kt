package com.kylecorry.sol.math.optimization

import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyList
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.math.Range
import org.junit.jupiter.api.Test

/**
 * Finding the highs and lows of a noisy signal.
 * Generated: short signals of small whole numbers, so that there are many ties and reversals, and 1 to 3 samples
 * to confirm each high or low.
 */
class ExtremaFinderPropertyTest {

    private data class Signal(val values: List<Float>, val debounce: Int) {
        val finder get() = NoisyExtremaFinder(1.0, debounce)

        // The signal as a function, which holds its first and last values outside of it
        fun valueAt(x: Double) = values[x.toInt().coerceIn(values.indices)].toDouble()

        fun fromList() = finder.find(values)

        fun fromFunction() = finder.find(Range(0.0, values.lastIndex.toDouble()), ::valueAt)
    }

    private fun anySignal() = anyValue {
        val values = anyList(anyInt(-5, 5), 1..15).value.map { it.toFloat() }
        Signal(values, anyInt(1, 3).value)
    }

    private fun alternate(extrema: List<Extremum>): Boolean {
        return extrema.zipWithNext().all { (a, b) -> a.isHigh != b.isHigh && a.point.x < b.point.x }
    }

    // A high is the highest value since the extremum before it, and a low is the lowest. Values after it aren't
    // checked, since a change too short to be confirmed is treated as noise.
    private fun areFurthestSincePrevious(signal: Signal, extrema: List<Extremum>): Boolean {
        var previous = 0
        return extrema.all { extremum ->
            val current = extremum.point.x.toInt()
            val since = (previous..current).map { signal.valueAt(it.toDouble()).toFloat() }
            previous = current
            extremum.point.y == if (extremum.isHigh) since.max() else since.min()
        }
    }

    @Test
    fun `highs and lows of a list alternate`() {
        checkThat(anySignal()).satisfies { alternate(it.fromList()) }
    }

    @Test
    fun `each extremum of a list is the furthest value since the one before it`() {
        checkThat(anySignal()).satisfies { areFurthestSincePrevious(it, it.fromList()) }
    }

    @Test
    fun `highs and lows of a function alternate`() {
        checkThat(anySignal()).satisfies { alternate(it.fromFunction()) }
    }

    @Test
    fun `each extremum of a function is the furthest value since the one before it`() {
        checkThat(anySignal()).satisfies { areFurthestSincePrevious(it, it.fromFunction()) }
    }
}

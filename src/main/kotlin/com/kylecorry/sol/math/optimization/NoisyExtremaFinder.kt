package com.kylecorry.sol.math.optimization

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.shared.Guards

class NoisyExtremaFinder(private val step: Double = 1.0, private val debounceCount: Int = 1) :
    IExtremaFinder, IListExtremaFinder {

    init {
        Guards.isPositive(step, "step")
    }

    override fun find(range: Range<Double>, fn: (x: Double) -> Double): List<Extremum> {
        val isDecreasing = fn(range.start) < fn(range.start - debounceCount * step)
        return find(range.start, range.end + debounceCount * step, step, isDecreasing, fn)
    }

    override fun find(values: List<Float>): List<Extremum> {
        require(step >= 1.0) { "step must be at least 1 for list input" }
        if (values.isEmpty()) {
            return emptyList()
        }
        val stride = step.toInt().toDouble()
        return find(0.0, values.lastIndex.toDouble(), stride, false) { values[it.toInt()].toDouble() }
    }

    private fun find(
        start: Double,
        end: Double,
        stride: Double,
        isDecreasingAtStart: Boolean,
        fn: (x: Double) -> Double
    ): List<Extremum> {
        val extrema = mutableListOf<Extremum>()
        var decreasing = isDecreasingAtStart
        var count = 0
        var saved = start
        var savedLevel = fn(start)
        var x = start

        while (x <= end) {
            val level = fn(x)
            val isFurther = if (decreasing) level < savedLevel else level > savedLevel

            if (isFurther) {
                savedLevel = level
                saved = x
                count = 0
            } else {
                count++
            }

            // A run of equal values hasn't turned around yet
            if (count > debounceCount && level != savedLevel) {
                extrema.add(Extremum(Vector2(saved.toFloat(), savedLevel.toFloat()), !decreasing))
                decreasing = !decreasing
                count = 0
                // The next extremum may be one of the values that confirmed this one, so revisit them
                x = saved
            }

            x += stride
        }

        return extrema
    }
}

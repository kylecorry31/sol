package com.kylecorry.sol.math.optimization

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.math.Vector2
import kotlin.math.min

class SimpleExtremaFinder(private val step: Double = 1.0) : IExtremaFinder, IListExtremaFinder {

    override fun find(range: Range<Double>, fn: (x: Double) -> Double): List<Extremum> {
        val extrema = mutableListOf<Extremum>()
        // Plateaus are only followed this far outside of the range, so that the search of a constant function ends
        val margin = range.end - range.start + step
        // Equal neighboring samples are treated as one plateau, since an extremum can fall between them
        var x = getPlateauStart(range.start, range.start - margin, fn)
        var previous = fn(x - step)
        while (x <= range.end) {
            val y = fn(x)
            var plateauEnd = x
            var next = fn(plateauEnd + step)
            while (next == y && plateauEnd < range.end + margin) {
                plateauEnd += step
                next = fn(plateauEnd + step)
            }

            val isHigh = previous < y && next < y
            val isLow = previous > y && next > y
            val center = (x + plateauEnd) / 2

            if ((isHigh || isLow) && center in range.start..range.end) {
                extrema.add(Extremum(Vector2(center.toFloat(), y.toFloat()), isHigh))
            }

            previous = y
            x = plateauEnd + step
        }
        return extrema
    }

    private fun getPlateauStart(x: Double, minimum: Double, fn: (x: Double) -> Double): Double {
        val y = fn(x)
        var start = x
        while (start > minimum && fn(start - step) == y) {
            start -= step
        }
        return start
    }

    override fun find(values: List<Float>): List<Extremum> {
        if (values.isEmpty()) {
            return emptyList()
        }
        val extrema = mutableListOf<Extremum>()
        var previous = values.first()
        var x = 0
        var next = previous
        while (x <= values.lastIndex) {
            val y = next
            val nextIdx = min(x + step.toInt(), values.lastIndex)
            next = values[nextIdx]
            val isHigh = previous < y && next < y
            val isLow = previous > y && next > y

            if (isHigh) {
                extrema.add(Extremum(Vector2(x.toFloat(), y), true))
            }

            if (isLow) {
                extrema.add(Extremum(Vector2(x.toFloat(), y), false))
            }

            previous = y
            x += step.toInt()
        }
        return extrema
    }

}

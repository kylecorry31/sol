package com.kylecorry.sol.math.interpolation

/**
 * A smooth function looked up from a table, for when computing it is too slow, which holds its end values past
 * either end of the table
 */
class LookupTable(private val from: Float, to: Float, size: Int, function: (Float) -> Float) {
    private val stepsPerUnit = (size - 1) / (to - from)
    private val values = FloatArray(size) { function(from + it / stepsPerUnit) }
    private val lastStart = size - 2

    fun at(x: Float): Float {
        val position = ((x - from) * stepsPerUnit).coerceIn(0f, lastStart + 1f)
        val below = position.toInt().coerceAtMost(lastStart)
        val start = values[below]
        return start + (values[below + 1] - start) * (position - below)
    }
}

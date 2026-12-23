package com.kylecorry.sol.math.regression

import com.kylecorry.sol.math.algebra.Matrix
import com.kylecorry.sol.math.algebra.dot
import com.kylecorry.sol.math.algebra.inverse

class WeightedLeastSquaresRegression(
    private val input: List<List<Float>>,
    private val output: List<Float>,
    private val weights: List<Float>
) : IRegression {

    private val inputs = input.firstOrNull()?.size ?: 0
    val b = fit()
    val coefs = b.getColumn(0).toList()

    override fun predict(x: List<Float>): Float {
        val input = Matrix.row(values = (x + listOf(1f)).toFloatArray())
        return input.dot(b)[0, 0]
    }

    private fun fit(): Matrix {
        val totalWeight = weights.sumOf { it.toDouble() }
        if (input.size <= 1 || totalWeight == 0.0) {
            return Matrix.column(values = FloatArray(inputs + 1))
        }

        // Center the values to avoid a loss of precision when they are far from 0
        val inputMeans = DoubleArray(inputs) { c ->
            input.indices.sumOf { r -> weights[r] * input[r][c].toDouble() } / totalWeight
        }
        val outputMean = output.indices.sumOf { r -> weights[r] * output[r].toDouble() } / totalWeight

        val x = Matrix.create(input.size, inputs) { r, c -> (input[r][c] - inputMeans[c]).toFloat() }
        val y = Matrix.create(output.size, 1) { r, _ -> (output[r] - outputMean).toFloat() }
        val xtw = Matrix.create(inputs, input.size) { r, c -> x[c, r] * weights[c] }
        val slopes = xtw.dot(x).inverse().dot(xtw.dot(y)).getColumn(0)
        val intercept = outputMean - slopes.indices.sumOf { slopes[it] * inputMeans[it] }

        return Matrix.column(values = slopes + intercept.toFloat())
    }

}

package com.kylecorry.sol.math.regression

class LeastSquaresRegression(
    input: List<List<Float>>,
    output: List<Float>
) : IRegression {

    private val regression = WeightedLeastSquaresRegression(input, output, List(input.size) { 1f })
    val b = regression.b
    val coefs = regression.coefs

    override fun predict(x: List<Float>): Float {
        return regression.predict(x)
    }

}

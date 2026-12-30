package com.kylecorry.sol.math.algebra

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.arithmetic.Arithmetic
import kotlin.math.sqrt
import kotlin.math.withSign

object Algebra {
    /**
     * Solves an equation of form mx + b = 0
     */
    fun solve(equation: LinearEquation): Float? {
        require(equation.m.isFinite()) { "m must be finite" }
        require(equation.b.isFinite()) { "b must be finite" }
        if (Arithmetic.isZero(equation.m)) {
            if (Arithmetic.isZero(equation.b)) {
                return 0f
            }
            return null
        }
        val solution = -equation.b / equation.m
        check(solution.isFinite())
        return solution
    }

    fun solve(equation: QuadraticEquation): Pair<Float, Float>? {
        require(equation.a.isFinite()) { "a must be finite" }
        require(equation.b.isFinite()) { "b must be finite" }
        require(equation.c.isFinite()) { "c must be finite" }
        if (Arithmetic.isZero(equation.a)) {
            val linear = solve(LinearEquation(equation.b, equation.c)) ?: return null
            check(linear.isFinite())
            return linear to linear
        }
        check(!Arithmetic.isZero(equation.a))

        val a = equation.a.toDouble()
        val b = equation.b.toDouble()
        val c = equation.c.toDouble()
        val discriminant = b * b - 4 * a * c
        check(discriminant.isFinite())
        if (discriminant < 0) {
            return null
        }

        // Subtracting the square root of the discriminant from a similar b loses precision, so the root where the
        // two add is calculated first and the other is derived from it (the product of the roots is c / a)
        val sum = -(b + sqrt(discriminant).withSign(b)) / 2
        val larger = (sum / a).toFloat()
        val smaller = if (sum == 0.0) larger else (c / sum).toFloat()
        val x1 = if (b < 0) larger else smaller
        val x2 = if (b < 0) smaller else larger
        check(x1.isFinite())
        check(x2.isFinite())
        return x1 to x2
    }

    fun inverse(equation: LinearEquation): LinearEquation {
        require(equation.m.isFinite()) { "m must be finite" }
        require(!Arithmetic.isZero(equation.m)) { "m must not be zero" }
        require(equation.b.isFinite()) { "b must be finite" }
        val inverse = LinearEquation(1 / equation.m, -equation.b / equation.m)
        check(inverse.m.isFinite())
        check(inverse.b.isFinite())
        return inverse
    }

    /**
     * Computes a polynomial
     * Ex. 1 + 2x + 5x^2 + x^4
     * polynomial(x, 1, 2, 5, 0, 1)
     */
    fun polynomial(x: Double, vararg coefficients: Double): Double {
        require(x.isFinite()) { "x must be finite" }
        var runningTotal = 0.0
        var xPower = 1.0
        for (i in coefficients.indices) {
            require(coefficients[i].isFinite()) { "coefficients must be finite, index: $i was ${coefficients[i]}" }
            runningTotal += xPower * coefficients[i]
            xPower *= x
        }

        check(runningTotal.isFinite())
        return runningTotal
    }

    fun getIntersection(equation1: LinearEquation, equation2: LinearEquation): Vector2? {
        require(equation1.m.isFinite()) { "equation1.m must be finite" }
        require(equation1.b.isFinite()) { "equation1.b must be finite" }
        require(equation2.m.isFinite()) { "equation2.m must be finite" }
        require(equation2.b.isFinite()) { "equation2.b must be finite" }
        val denominator = equation1.m - equation2.m
        if (Arithmetic.isZero(denominator)) {
            return null
        }

        val x = (equation2.b - equation1.b) / denominator
        val y = equation1.evaluate(x)
        check(x.isFinite())
        check(y.isFinite())

        return Vector2(x, y)
    }

}

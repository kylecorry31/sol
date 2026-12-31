package com.kylecorry.sol.math.algebra

import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.assume
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * Solving quadratic equations.
 * Generated: whole number coefficients up to 10,000, many with a b term far larger than the others, where
 * subtracting nearly equal numbers loses precision.
 */
class AlgebraPropertyTest {

    private fun anyCoefficient() = anyValue {
        val limit = anyOf(10, 10_000).value
        anyInt(-limit, limit).value.toFloat()
    }

    private fun anyEquation() = anyValue {
        val coefficient = anyCoefficient()
        QuadraticEquation(coefficient.value, coefficient.value, coefficient.value)
    }

    // The error of a root, judged against the size of the terms that should cancel out
    private fun solves(equation: QuadraticEquation, x: Float): Boolean {
        val terms = listOf(equation.a.toDouble() * x * x, equation.b.toDouble() * x, equation.c.toDouble())
        return abs(terms.sum()) <= 1e-5 * terms.sumOf { abs(it) } + 1e-5
    }

    // Equations without an x term or without real roots have no roots to check
    @Test
    fun `both roots solve the equation`() {
        checkThat(anyEquation()).satisfies { equation ->
            assume(equation.a != 0f || equation.b != 0f)
            val roots = Algebra.solve(equation)
            assume(roots != null)
            solves(equation, roots!!.first) && solves(equation, roots.second)
        }
    }
}

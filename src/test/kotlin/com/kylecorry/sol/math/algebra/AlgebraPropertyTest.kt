package com.kylecorry.sol.math.algebra

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseInt
import com.kylecorry.lynx.everySample
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * Solving quadratic equations.
 * Generated: whole number coefficients up to 10,000, many with a b term far larger than the others, where
 * subtracting nearly equal numbers loses precision.
 */
class AlgebraPropertyTest {

    private fun Random.coefficient(): Float {
        return (if (nextBoolean()) edgeCaseInt(-10..10) else edgeCaseInt(-10_000..10_000)).toFloat()
    }

    private fun Random.equation() = QuadraticEquation(coefficient(), coefficient(), coefficient())

    // The error of a root, judged against the size of the terms that should cancel out
    private fun solves(equation: QuadraticEquation, x: Float): Boolean {
        val terms = listOf(equation.a.toDouble() * x * x, equation.b.toDouble() * x, equation.c.toDouble())
        return abs(terms.sum()) <= 1e-5 * terms.sumOf { abs(it) } + 1e-5
    }

    // Equations without an x term have no roots to check
    @Test
    fun `both roots solve the equation`() {
        checkThat(everySample(2000) { equation() }).satisfies { equation ->
            val roots = Algebra.solve(equation)
            (equation.a == 0f && equation.b == 0f) || roots == null ||
                (solves(equation, roots.first) && solves(equation, roots.second))
        }
    }
}

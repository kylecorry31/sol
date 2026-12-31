package com.kylecorry.sol.math.algebra

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseFloat
import com.kylecorry.lynx.edgeCaseInt
import com.kylecorry.lynx.everySample
import org.junit.jupiter.api.Test
import kotlin.math.pow
import kotlin.random.Random

/**
 * Writing polynomials as text and reading them back.
 * Generated: up to 4 terms with whole, tiny, and huge coefficients, and exponents from -3 to 6.
 */
class PolynomialPropertyTest {

    // Magnitudes from a millionth to a billion are written in scientific notation at both ends
    private fun Random.coefficient(): Float {
        if (nextBoolean()) return edgeCaseInt(-5..5).toFloat()
        return edgeCaseFloat(-1f, 1f) * 10f.pow(edgeCaseInt(-12..12))
    }

    private fun Random.polynomial(): Polynomial {
        return Polynomial(List(edgeCaseInt(0..4)) { PolynomialTerm(coefficient(), edgeCaseInt(-3..6)) })
    }

    @Test
    fun `a polynomial can be parsed from its string`() {
        checkThat(everySample(2000) { polynomial() }).satisfies { polynomial ->
            Polynomial.of(polynomial.toString()) == polynomial
        }
    }
}

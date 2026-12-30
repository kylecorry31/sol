package com.kylecorry.sol.math.algebra

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.lynx.edgeInt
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
        if (nextBoolean()) return edgeInt(-5..5).toFloat()
        return edgeFloat(-1f, 1f) * 10f.pow(edgeInt(-12..12))
    }

    private fun Random.polynomial(): Polynomial {
        return Polynomial(List(edgeInt(0..4)) { PolynomialTerm(coefficient(), edgeInt(-3..6)) })
    }

    @Test
    fun `a polynomial can be parsed from its string`() {
        checkProperty(2000, generate = { polynomial() }) { polynomial ->
            Polynomial.of(polynomial.toString()) == polynomial
        }
    }
}

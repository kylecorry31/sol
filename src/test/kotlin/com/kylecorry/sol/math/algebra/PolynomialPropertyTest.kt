package com.kylecorry.sol.math.algebra

import com.kylecorry.lynx.anyBoolean
import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyList
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import org.junit.jupiter.api.Test
import kotlin.math.pow

/**
 * Writing polynomials as text and reading them back.
 * Generated: up to 4 terms with whole, tiny, and huge coefficients, and exponents from -3 to 6.
 */
class PolynomialPropertyTest {

    // Magnitudes from a millionth to a billion are written in scientific notation at both ends
    private fun anyCoefficient() = anyValue {
        if (anyBoolean().value) anyInt(-5, 5).value.toFloat()
        else anyFloat(-1f, 1f).value * 10f.pow(anyInt(-12, 12).value)
    }

    private fun anyPolynomial() = anyValue {
        val term = anyValue { PolynomialTerm(anyCoefficient().value, anyInt(-3, 6).value) }
        Polynomial(anyList(term, 0..4).value)
    }

    @Test
    fun `a polynomial can be parsed from its string`() {
        checkThat(anyPolynomial()).satisfies { polynomial ->
            Polynomial.of(polynomial.toString()) == polynomial
        }
    }
}

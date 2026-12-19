package com.kylecorry.sol.math.interpolation

import kotlin.math.sin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class LookupTableTest {

    private val table = LookupTable(-2f, 2f, 257, ::sin)

    @ParameterizedTest
    @CsvSource("-2", "-1.234", "0", "0.5", "1.999", "2")
    fun matchesTheFunctionInsideTheTable(x: Float) {
        assertEquals(sin(x), table.at(x), 0.0001f)
    }

    @ParameterizedTest
    @CsvSource("-5, -2", "-2.001, -2", "2.5, 2", "100, 2")
    fun holdsTheEndValuesPastTheTable(x: Float, end: Float) {
        assertEquals(sin(end), table.at(x), 0.00001f)
    }
}

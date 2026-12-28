package com.kylecorry.sol.science.astronomy.corrections

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

internal class TerrestrialTimeTest {

    @ParameterizedTest
    @CsvSource(
        // USNO, observed
        "1900, -2.70, 0.01",
        "1973, 43.37, 0.5",
        "2017, 68.59, 0.5",
        "2024, 69.18, 0.5",
        // USNO, predicted
        "2033, 70.98, 0.5",
        // It must be continuous
        "1899.999, -2.70, 5",
        "2029.999, 69.97, 0.01",
        "2030, 69.97, 0.01"
    )
    fun getDeltaT(year: Double, expected: Double, tolerance: Double) {
        assertEquals(expected, TerrestrialTime.getDeltaT(year), tolerance)
    }
}

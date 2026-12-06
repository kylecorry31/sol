package com.kylecorry.sol.science.oceanography.waterlevel

import com.kylecorry.sol.science.oceanography.Oceanography
import com.kylecorry.sol.science.oceanography.TidalHarmonic
import com.kylecorry.sol.science.oceanography.TideConstituent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.ZoneId
import java.time.ZonedDateTime

internal class AboveMeanLowerLowWaterCalculatorTest {

    @Test
    fun calculate() {
        val harmonics = listOf(
            TidalHarmonic(TideConstituent.M2, 1.66f, 2.3f),
            TidalHarmonic(TideConstituent.S2, 0.35f, 25f),
            TidalHarmonic(TideConstituent.K1, 0.2f, 166.1f),
            TidalHarmonic(TideConstituent.O1, 0.15f, 202f)
        )
        val time = ZonedDateTime.of(2021, 12, 22, 2, 35, 0, 0, ZoneId.of("America/New_York"))

        val level = AboveMeanLowerLowWaterCalculator(harmonics).calculate(time)

        val expected = HarmonicWaterLevelCalculator(harmonics).calculate(time) -
                Oceanography.getMeanLowerLowWater(harmonics)
        assertEquals(expected, level, 0.0001f)
    }
}

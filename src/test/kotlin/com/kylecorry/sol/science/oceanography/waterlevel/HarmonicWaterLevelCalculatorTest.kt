package com.kylecorry.sol.science.oceanography.waterlevel

import com.kylecorry.sol.science.oceanography.TidalHarmonic
import com.kylecorry.sol.science.oceanography.TideConstituent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

internal class HarmonicWaterLevelCalculatorTest {

    @Test
    fun calculate() {
        val harmonics = listOf(
            TidalHarmonic(TideConstituent.M2, 1.66f, 2.3f),
            TidalHarmonic(TideConstituent.S2, 0.35f, 25f),
            TidalHarmonic(TideConstituent.N2, 0.41f, 345.8f),
            TidalHarmonic(TideConstituent.K1, 0.2f, 166.1f),
            TidalHarmonic(TideConstituent.O1, 0.15f, 202f),
            TidalHarmonic(TideConstituent.P1, 0.07f, 176.6f),
            TidalHarmonic(TideConstituent.M4, 0.19f, 35.8f),
            TidalHarmonic(TideConstituent.K2, 0.1f, 21.7f),
            TidalHarmonic(TideConstituent.L2, 0.04f, 349.9f),
            TidalHarmonic(TideConstituent.MS4, 0.05f, 106.4f),
            TidalHarmonic(TideConstituent.Z0, 0f, 0f)
        )

        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2021, 12, 22)

        val calculator = HarmonicWaterLevelCalculator(harmonics)

        val delta = 0.35f
        assertEquals(
            calculator.calculate(
                ZonedDateTime.of(date, LocalTime.of(2, 35), zone)
            ), -1.69f, delta
        )
        assertEquals(
            calculator.calculate(
                ZonedDateTime.of(date, LocalTime.of(9, 27), zone)
            ), 1.59f, delta
        )
        assertEquals(
            calculator.calculate(
                ZonedDateTime.of(date, LocalTime.of(15, 27), zone)
            ), -1.59f, delta
        )
        assertEquals(
            calculator.calculate(
                ZonedDateTime.of(date, LocalTime.of(22, 0), zone)
            ), 1.13f, delta
        )
    }

    // Expected heights are the monthly means of NOAA's hourly predictions for Charleston, SC (8665530) above mean sea level
    @ParameterizedTest
    @CsvSource(
        "2026-01-16T12:00:00Z, -0.128",
        "2026-03-16T12:00:00Z, -0.066",
        "2026-06-16T00:00:00Z, -0.034",
        "2026-08-16T12:00:00Z, 0.053",
        "2026-10-16T12:00:00Z, 0.159",
        "2026-12-16T12:00:00Z, -0.04",
    )
    fun calculatesSeasonalSeaLevel(time: String, expected: Float) {
        val calculator = HarmonicWaterLevelCalculator(
            listOf(
                TidalHarmonic(TideConstituent.SA, 0.101f, 173.2f),
                TidalHarmonic(TideConstituent.SSA, 0.076f, 49.2f)
            )
        )

        assertEquals(expected, calculator.calculate(ZonedDateTime.parse(time)), 0.01f)
    }

    // Expected heights are from pyTMD for unit amplitude constituents with zero phase
    @Test
    fun usesNodalCorrectionsForTheDate() {
        val harmonics = listOf(
            TidalHarmonic(TideConstituent.M2, 1f, 0f),
            TidalHarmonic(TideConstituent.K1, 1f, 0f),
            TidalHarmonic(TideConstituent.O1, 1f, 0f)
        )
        val calculator = HarmonicWaterLevelCalculator(harmonics)

        assertEquals(
            0.7992f - 0.9693f - 0.5533f,
            calculator.calculate(ZonedDateTime.of(2020, 3, 15, 6, 0, 0, 0, ZoneId.of("UTC"))),
            0.02f
        )
        assertEquals(
            0.1778f - 0.996f - 0.0742f,
            calculator.calculate(ZonedDateTime.of(2030, 3, 15, 6, 0, 0, 0, ZoneId.of("UTC"))),
            0.02f
        )
    }

    @Test
    fun calculateSeriesMatchesCalculate() {
        val harmonics = listOf(
            TidalHarmonic(TideConstituent.M2, 1.66f, 2.3f),
            TidalHarmonic(TideConstituent.S2, 0.35f, 25f),
            TidalHarmonic(TideConstituent.N2, 0.41f, 345.8f),
            TidalHarmonic(TideConstituent.K1, 0.2f, 166.1f),
            TidalHarmonic(TideConstituent.O1, 0.15f, 202f),
            TidalHarmonic(TideConstituent.M4, 0.19f, 35.8f),
            TidalHarmonic(TideConstituent.SA, 0.06f, 145.3f),
            TidalHarmonic(TideConstituent.Z0, 0.5f, 0f)
        )
        val start = ZonedDateTime.of(2021, 12, 22, 2, 35, 10, 0, ZoneId.of("America/New_York"))
        val step = Duration.ofMinutes(7)
        val count = 1000
        val calculator = HarmonicWaterLevelCalculator(harmonics)

        val series = HarmonicWaterLevelCalculator(harmonics).calculate(start, step, count)

        for (i in 0 until count) {
            val expected = calculator.calculate(start.plus(step.multipliedBy(i.toLong())))
            assertEquals(expected, series[i], 0.0001f)
        }
    }
}

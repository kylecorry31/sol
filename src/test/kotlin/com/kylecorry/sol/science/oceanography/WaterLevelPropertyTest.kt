package com.kylecorry.sol.science.oceanography

import com.kylecorry.lynx.anyBoolean
import com.kylecorry.lynx.anyElement
import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyList
import com.kylecorry.lynx.anyLong
import com.kylecorry.lynx.anyPair
import com.kylecorry.lynx.anySet
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.science.oceanography.waterlevel.GapWaterLevelCalculator
import com.kylecorry.sol.science.oceanography.waterlevel.HarmonicWaterLevelCalculator
import com.kylecorry.sol.science.oceanography.waterlevel.LunitidalWaterLevelCalculator
import com.kylecorry.sol.science.oceanography.waterlevel.RuleOfTwelfthsWaterLevelCalculator
import com.kylecorry.sol.tests.anyCoordinate
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * Estimating water levels from tides.
 * Generated: a high and low tide 1 to 13 hours apart, sets of tidal harmonics, and lunitidal intervals.
 */
class WaterLevelPropertyTest {

    private data class Harmonics(val harmonics: List<TidalHarmonic>, val start: ZonedDateTime, val step: Duration)

    private data class Lunitidal(val location: Coordinate, val interval: Duration, val times: List<ZonedDateTime>)

    private fun anyTime() = anyValue {
        val seconds = anyLong(600_000_000, 2_200_000_000).value
        ZonedDateTime.ofInstant(Instant.ofEpochSecond(seconds), ZoneOffset.UTC)
    }

    private fun anyTides() = anyValue {
        val start = anyTime().value
        val end = start.plusMinutes(anyLong(60, 800).value)
        val low = anyFloat(-5f, 0f).value
        val high = low + anyFloat(0.1f, 8f).value
        if (anyBoolean().value) Tide.low(start, low) to Tide.high(end, high)
        else Tide.high(start, high) to Tide.low(end, low)
    }

    private fun anyGapFrequency() = anyFloat(0.1f, 1f)

    private fun anyHarmonics() = anyValue {
        val constituents = anySet(anyElement(TideConstituent.entries), 1..7).value
        val harmonics = constituents.map {
            TidalHarmonic(it, anyFloat(0f, 2f).value, anyFloat(0f, 360f).value)
        }
        Harmonics(harmonics, anyTime().value, Duration.ofSeconds(anyLong(60, 20_000).value))
    }

    // 8 times within two weeks of each other, in any order
    private fun anyLunitidal() = anyValue {
        val location = anyCoordinate(maxLatitude = 60.0).value
        val interval = Duration.ofMinutes(anyLong(0, 744).value)
        val start = anyTime().value
        val offsets = anyList(anyLong(0, 20_000), 8..8).value
        Lunitidal(location, interval, offsets.map { start.plusMinutes(it) })
    }

    // 21 evenly spaced levels from the first tide to the second
    private fun ruleOfTwelfthsLevels(first: Tide, second: Tide): List<Float> {
        val length = Duration.between(first.time, second.time)
        val calculator = RuleOfTwelfthsWaterLevelCalculator(first, second)
        return (0..20).map { calculator.calculate(first.time.plus(length.multipliedBy(it.toLong()).dividedBy(20))) }
    }

    private fun isAt(level: Float, tide: Tide) = abs(level - checkNotNull(tide.height)) < 1e-2f

    @Test
    fun `rule of twelfths levels start and end on the tides`() {
        checkThat(anyTides()).satisfies { (first, second) ->
            val levels = ruleOfTwelfthsLevels(first, second)
            isAt(levels.first(), first) && isAt(levels.last(), second)
        }
    }

    @Test
    fun `rule of twelfths levels only move towards the second tide`() {
        checkThat(anyTides()).satisfies { (first, second) ->
            ruleOfTwelfthsLevels(first, second)
                .zipWithNext { a, b -> if (first.isHigh) a - b else b - a }
                .all { it >= -1e-4f }
        }
    }

    @Test
    fun `gap levels start and end on the tides`() {
        checkThat(anyPair(anyTides(), anyGapFrequency())).satisfies { tides, frequency ->
            val (first, second) = tides
            val calculator = GapWaterLevelCalculator(first, second, frequency)
            isAt(calculator.calculate(first.time), first) && isAt(calculator.calculate(second.time), second)
        }
    }

    // Checked every 10 minutes
    @Test
    fun `gap levels stay between the tides`() {
        checkThat(anyPair(anyTides(), anyGapFrequency())).satisfies { tides, frequency ->
            val (first, second) = tides
            val heights = listOf(checkNotNull(first.height), checkNotNull(second.height))
            val range = heights.min() - 1e-2f..heights.max() + 1e-2f
            val calculator = GapWaterLevelCalculator(first, second, frequency)
            val length = Duration.between(first.time, second.time).toMinutes()
            (0..length step 10).all { calculator.calculate(first.time.plusMinutes(it)) in range }
        }
    }

    @Test
    fun `bulk harmonic levels match single levels`() {
        checkThat(anyHarmonics()).satisfies { (harmonics, start, step) ->
            val levels = HarmonicWaterLevelCalculator(harmonics).calculate(start, step, 100)
            val single = HarmonicWaterLevelCalculator(harmonics)
            levels.indices.all { abs(levels[it] - single.calculate(start.plus(step.multipliedBy(it.toLong())))) < 1e-2f }
        }
    }

    @Test
    fun `lunitidal levels do not depend on what was calculated before`() {
        checkThat(anyLunitidal()).satisfies { (location, interval, times) ->
            val calculator = LunitidalWaterLevelCalculator(interval, location)
            times.all {
                abs(calculator.calculate(it) - LunitidalWaterLevelCalculator(interval, location).calculate(it)) < 1e-2f
            }
        }
    }
}

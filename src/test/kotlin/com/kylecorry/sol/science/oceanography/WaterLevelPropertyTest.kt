package com.kylecorry.sol.science.oceanography

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseDouble
import com.kylecorry.lynx.edgeCaseFloat
import com.kylecorry.lynx.edgeCaseLong
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.science.oceanography.waterlevel.GapWaterLevelCalculator
import com.kylecorry.sol.science.oceanography.waterlevel.HarmonicWaterLevelCalculator
import com.kylecorry.sol.science.oceanography.waterlevel.LunitidalWaterLevelCalculator
import com.kylecorry.sol.science.oceanography.waterlevel.RuleOfTwelfthsWaterLevelCalculator
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.random.Random

/**
 * Estimating water levels from tides.
 * Generated: a high and low tide 1 to 13 hours apart, sets of tidal harmonics, and lunitidal intervals.
 */
class WaterLevelPropertyTest {

    private data class Harmonics(val harmonics: List<TidalHarmonic>, val start: ZonedDateTime, val step: Duration)

    private data class Lunitidal(val location: Coordinate, val interval: Duration, val times: List<ZonedDateTime>)

    private fun Random.time(): ZonedDateTime {
        return ZonedDateTime.ofInstant(Instant.ofEpochSecond(edgeCaseLong(600_000_000L..2_200_000_000)), ZoneOffset.UTC)
    }

    private fun Random.tides(): Pair<Tide, Tide> {
        val start = time()
        val end = start.plusMinutes(edgeCaseLong(60L..800))
        val low = edgeCaseFloat(-5f, 0f)
        val high = low + edgeCaseFloat(0.1f, 8f)
        return if (nextBoolean()) Tide.low(start, low) to Tide.high(end, high)
        else Tide.high(start, high) to Tide.low(end, low)
    }

    private fun Random.harmonics(): Harmonics {
        val harmonics = TideConstituent.entries.shuffled(this).take(nextInt(1, 8)).map {
            TidalHarmonic(it, edgeCaseFloat(0f, 2f), edgeCaseFloat(0f, 360f))
        }
        return Harmonics(harmonics, time(), Duration.ofSeconds(edgeCaseLong(60L..20_000)))
    }

    // 8 times within two weeks of each other, in any order
    private fun Random.lunitidal(): Lunitidal {
        val location = Coordinate(edgeCaseDouble(-60.0, 60.0), edgeCaseDouble(-180.0, 180.0))
        val interval = Duration.ofMinutes(edgeCaseLong(0L..744))
        val start = time()
        return Lunitidal(location, interval, List(8) { start.plusMinutes(edgeCaseLong(0L..20_000)) })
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
        checkThat(everySample(300) { tides() }).satisfies { (first, second) ->
            val levels = ruleOfTwelfthsLevels(first, second)
            isAt(levels.first(), first) && isAt(levels.last(), second)
        }
    }

    @Test
    fun `rule of twelfths levels only move towards the second tide`() {
        checkThat(everySample(300) { tides() }).satisfies { (first, second) ->
            ruleOfTwelfthsLevels(first, second)
                .zipWithNext { a, b -> if (first.isHigh) a - b else b - a }
                .all { it >= -1e-4f }
        }
    }

    @Test
    fun `gap levels start and end on the tides`() {
        checkThat(everySample(300) { tides() to edgeCaseFloat(0.1f, 1f) }).satisfies { (tides, frequency) ->
            val (first, second) = tides
            val calculator = GapWaterLevelCalculator(first, second, frequency)
            isAt(calculator.calculate(first.time), first) && isAt(calculator.calculate(second.time), second)
        }
    }

    // Checked every 10 minutes
    @Test
    fun `gap levels stay between the tides`() {
        checkThat(everySample(300) { tides() to edgeCaseFloat(0.1f, 1f) }).satisfies { (tides, frequency) ->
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
        checkThat(everySample(30) { harmonics() }).satisfies { (harmonics, start, step) ->
            val levels = HarmonicWaterLevelCalculator(harmonics).calculate(start, step, 100)
            val single = HarmonicWaterLevelCalculator(harmonics)
            levels.indices.all { abs(levels[it] - single.calculate(start.plus(step.multipliedBy(it.toLong())))) < 1e-2f }
        }
    }

    @Test
    fun `lunitidal levels do not depend on what was calculated before`() {
        checkThat(everySample(60) { lunitidal() }).satisfies { (location, interval, times) ->
            val calculator = LunitidalWaterLevelCalculator(interval, location)
            times.all {
                abs(calculator.calculate(it) - LunitidalWaterLevelCalculator(interval, location).calculate(it)) < 1e-2f
            }
        }
    }
}

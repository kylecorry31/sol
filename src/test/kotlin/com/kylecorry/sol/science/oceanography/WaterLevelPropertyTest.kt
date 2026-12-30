package com.kylecorry.sol.science.oceanography

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeDouble
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.lynx.edgeLong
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

class WaterLevelPropertyTest {

    private fun Random.time(): ZonedDateTime {
        return ZonedDateTime.ofInstant(Instant.ofEpochSecond(edgeLong(600_000_000L..2_200_000_000)), ZoneOffset.UTC)
    }

    private fun Random.tides(): Pair<Tide, Tide> {
        val start = time()
        val end = start.plusMinutes(edgeLong(60L..800))
        val low = edgeFloat(-5f, 0f)
        val high = low + edgeFloat(0.1f, 8f)
        return if (nextBoolean()) Tide.low(start, low) to Tide.high(end, high)
        else Tide.high(start, high) to Tide.low(end, low)
    }

    @Test
    fun interpolatedLevelsStayBetweenTheTides() {
        checkProperty(300, seed = 1, generate = { tides() }) { (first, second) ->
            val height = Duration.between(first.time, second.time)
            val calculator = RuleOfTwelfthsWaterLevelCalculator(first, second)
            val levels = (0..20).map { calculator.calculate(first.time.plus(height.multipliedBy(it.toLong()).dividedBy(20))) }
            val steps = levels.zipWithNext { a, b -> if (first.isHigh) a - b else b - a }
            abs(levels.first() - first.height!!) < 1e-2f && abs(levels.last() - second.height!!) < 1e-2f &&
                steps.all { it >= -1e-4f }
        }
    }

    @Test
    fun gapsStartAndEndOnTheTides() {
        checkProperty(300, seed = 1, generate = { tides() to edgeFloat(0.1f, 1f) }) { (tides, frequency) ->
            val (first, second) = tides
            val firstHeight = checkNotNull(first.height)
            val secondHeight = checkNotNull(second.height)
            val calculator = GapWaterLevelCalculator(first, second, frequency)
            val low = minOf(firstHeight, secondHeight)
            val high = maxOf(firstHeight, secondHeight)
            val length = Duration.between(first.time, second.time).toMinutes()
            abs(calculator.calculate(first.time) - firstHeight) < 1e-2f &&
                abs(calculator.calculate(second.time) - secondHeight) < 1e-2f &&
                (0..length step 10).all { calculator.calculate(first.time.plusMinutes(it)) in low - 1e-2f..high + 1e-2f }
        }
    }

    @Test
    fun bulkHarmonicLevelsMatchSingleLevels() {
        checkProperty(30, seed = 1, generate = {
            val harmonics = TideConstituent.entries.shuffled(this).take(nextInt(1, 8)).map {
                TidalHarmonic(it, edgeFloat(0f, 2f), edgeFloat(0f, 360f))
            }
            Triple(harmonics, time(), Duration.ofSeconds(edgeLong(60L..20_000)))
        }) { (harmonics, start, step) ->
            val levels = HarmonicWaterLevelCalculator(harmonics).calculate(start, step, 100)
            val single = HarmonicWaterLevelCalculator(harmonics)
            levels.indices.all { abs(levels[it] - single.calculate(start.plus(step.multipliedBy(it.toLong())))) < 1e-2f }
        }
    }

    @Test
    fun lunitidalLevelsDoNotDependOnWhatWasCalculatedBefore() {
        checkProperty(60, seed = 1, generate = {
            val location = Coordinate(edgeDouble(-60.0, 60.0), edgeDouble(-180.0, 180.0))
            val interval = Duration.ofMinutes(edgeLong(0L..744))
            val start = time()
            Triple(location, interval, List(8) { start.plusMinutes(edgeLong(0L..20_000)) })
        }) { (location, interval, times) ->
            val calculator = LunitidalWaterLevelCalculator(interval, location)
            times.all {
                abs(calculator.calculate(it) - LunitidalWaterLevelCalculator(interval, location).calculate(it)) < 1e-2f
            }
        }
    }
}
